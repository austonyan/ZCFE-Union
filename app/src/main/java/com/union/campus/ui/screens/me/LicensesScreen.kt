package com.union.campus.ui.screens.me

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import com.union.campus.R
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 开源许可：AboutLibraries 在构建期收集依赖与许可证，运行时只读生成的资源。
 * 列表本身自带库详情（许可证全文、项目主页），点击条目即可查看。
 */
@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        title = "开源许可",
        subtitle = "第三方库与许可证",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        val resources = LocalResources.current
        val libraries by produceLibraries {
            withContext(Dispatchers.IO) {
                resources.openRawResource(R.raw.aboutlibraries)
                    .bufferedReader()
                    .use { it.readText() }
            }
        }
        val motion = rememberPrismMotion()
        val loaded = libraries
        // 读取完成时列表淡入、骨架淡出，不再让整页"啪"地换掉。
        Crossfade(
            targetState = loaded,
            animationSpec = motion.tween(PrismMotion.Quick),
            label = "licenses-state",
        ) { libs ->
            if (libs == null) {
                Box(
                    Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    PrismLoadingBlock(label = "正在读取开源许可")
                }
            } else {
                LibrariesContainer(
                    libraries = libs,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
}