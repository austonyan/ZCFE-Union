/*
 * Copyright 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * M3 1.5.0 LoadingIndicator.kt 的形变/旋转与几何算法，仅把每节点驱动上提为共享时钟。
 * 七个原生多边形、归一化、旋转安全缩放、弹簧超调及 650/4666ms 节奏均保留；
 * 实验 API 仍隔离在一个文件。规格只从 PrismMotionConfig 取，不另调 MotionScheme。
 */
@Stable
private class PrismLoadingClock {
    val consumers = PrismLoopConsumers()
    val morphProgress = Animatable(0f)
    val globalRotation = Animatable(0f)
    var morphRotationTargetAngle by mutableFloatStateOf(90f)
    var currentMorphIndex by mutableIntStateOf(0)
    val geometry by lazy(LazyThreadSafetyMode.NONE) { LoadingGeometry() }
}

private class LoadingGeometry {
    private val polygons = LoadingIndicatorDefaults.IndeterminateIndicatorPolygons
    val morphs = polygons.indices.map { index ->
        Morph(polygons[index].normalized(), polygons[(index + 1) % polygons.size].normalized())
    }
    val scaleFactor: Float = run {
        var scale = 1f
        val bounds = FloatArray(4)
        val maxBounds = FloatArray(4)
        polygons.forEach { polygon ->
            polygon.calculateBounds(bounds)
            polygon.calculateMaxBounds(maxBounds)
            val scaleX = (bounds[2] - bounds[0]) / (maxBounds[2] - maxBounds[0])
            val scaleY = (bounds[3] - bounds[1]) / (maxBounds[3] - maxBounds[1])
            scale = min(scale, max(scaleX, scaleY))
        }
        scale * LoadingIndicatorDefaults.IndicatorSize.value /
            min(LoadingIndicatorDefaults.ContainerWidth.value, LoadingIndicatorDefaults.ContainerHeight.value)
    }
}

private val LocalPrismLoadingClock = compositionLocalOf<PrismLoadingClock?> { null }

/** 按消费者生命周期开停；Crossfade 退场层仍计数，不能提前切回各自的原生驱动。 */
@Composable
internal fun PrismLoadingScope(content: @Composable () -> Unit) {
    val motion = rememberPrismMotion()
    val clock = remember(motion) { PrismLoadingClock() }
    if (motion.enabled && clock.consumers.count > 0) {
        LaunchedEffect(clock) {
            clock.morphProgress.snapTo(0f)
            clock.globalRotation.snapTo(0f)
            clock.currentMorphIndex = 0
            clock.morphRotationTargetAngle = 90f
            coroutineScope {
                val animate = {
                    launch {
                        while (true) {
                            val deferred = async {
                                val result = clock.morphProgress.animateTo(1f, motion.loadingMorphSpec)
                                if (result.endReason == AnimationEndReason.Finished) {
                                    clock.currentMorphIndex = (clock.currentMorphIndex + 1) % clock.geometry.morphs.size
                                    clock.morphProgress.snapTo(0f)
                                    clock.morphRotationTargetAngle = (clock.morphRotationTargetAngle + 90f) % 360f
                                }
                            }
                            delay(PrismMotion.LoadingMorphInterval)
                            deferred.await()
                        }
                    }
                    launch { clock.globalRotation.animateTo(360f, motion.loadingRotationSpec) }
                }
                when (val policy = coroutineContext[InfiniteAnimationPolicy]) {
                    null -> animate()
                    else -> policy.onInfiniteOperation { animate() }
                }
            }
        }
    }
    CompositionLocalProvider(LocalPrismLoadingClock provides clock, content = content)
}

/** Expressive 加载指示；单独预览保留原生实现，正式主题内共享两路原生动画状态。 */
@Composable
fun PrismLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = rememberPrismMotion()
    if (!motion.enabled) {
        CircularProgressIndicator(
            progress = { 0.75f },
            modifier = modifier.size(size).clearAndSetSemantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
            color = color,
            strokeWidth = strokeWidth,
        )
        return
    }
    val clock = LocalPrismLoadingClock.current
    if (clock == null) {
        LoadingIndicator(modifier = modifier.size(size), color = color)
        return
    }
    TrackPrismLoopConsumer(clock.consumers)
    val geometry = clock.geometry
    Box(
        modifier = modifier.size(size)
            .semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .clip(LoadingIndicatorDefaults.containerShape),
        contentAlignment = Alignment.Center,
    ) {
        // 与原生内层一致：外部约束非正方形时仍居中绘制正方形，不能拉伸多边形。
        Spacer(
            Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).drawWithCache {
                val path = Path()
                val matrix = Matrix()
                onDrawBehind {
                    // 只在绘制期读进度；所有尺寸/颜色节点共用时钟，但保留自己的 Path/Matrix。
                    val progress = clock.morphProgress.value
                    geometry.morphs[clock.currentMorphIndex].toPath(progress = progress, path = path, startAngle = 0)
                    matrix.reset()
                    matrix.scale(x = this.size.width * geometry.scaleFactor, y = this.size.height * geometry.scaleFactor)
                    path.transform(matrix)
                    path.translate(this.size.center - path.getBounds().center)
                    rotate(progress * 90f + clock.morphRotationTargetAngle + clock.globalRotation.value) {
                        drawPath(path, color)
                    }
                }
            },
        )
    }
}
