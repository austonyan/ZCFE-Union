package com.union.campus.ui.prism

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.IntOffset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 纯 JVM：不建 Composition、不读 Android 设置，也不锁定上游弹簧的内部阻尼/刚度。 */
class PrismMotionConfigTest {
    private fun <T> factories(config: PrismMotionConfig): List<FiniteAnimationSpec<T>> = listOf(
        config.fastEffects(), config.defaultEffects(), config.slowEffects(),
        config.fastSpatial(), config.defaultSpatial(), config.slowSpatial(),
    )

    /** 每次都返回新实例，防止只因上游恰好缓存而漏测桥自己的缓存与六格映射。 */
    private class RecordingScheme : MotionScheme {
        val calls = IntArray(6)
        val produced = arrayOfNulls<FiniteAnimationSpec<*>>(6)

        private fun <T> next(slot: Int): FiniteAnimationSpec<T> {
            calls[slot]++
            return TweenSpec<T>(durationMillis = PrismMotion.Standard + slot).also { produced[slot] = it }
        }

        override fun <T> fastEffectsSpec() = next<T>(0)
        override fun <T> defaultEffectsSpec() = next<T>(1)
        override fun <T> slowEffectsSpec() = next<T>(2)
        override fun <T> fastSpatialSpec() = next<T>(3)
        override fun <T> defaultSpatialSpec() = next<T>(4)
        override fun <T> slowSpatialSpec() = next<T>(5)
    }

    @Test
    fun disabledFactoriesSnapImmediatelyWithoutCallingScheme() {
        val scheme = RecordingScheme()
        val config = PrismMotionConfig(enabled = false, scheme = scheme)
        factories<Float>(config).forEach { spec ->
            assertTrue(spec is SnapSpec<*>)
            val vector = spec.vectorize(Float.VectorConverter)
            val start = AnimationVector1D(0f)
            val end = AnimationVector1D(1f)
            val velocity = AnimationVector1D(0f)
            assertEquals(0L, vector.getDurationNanos(start, end, velocity))
            assertEquals(1f, vector.getValueFromNanos(0L, start, end, velocity).value, 0f)
        }
        assertArrayEquals(IntArray(6), scheme.calls)
    }

    @Test
    fun enabledFactoriesForwardEachSlotAndCacheEvenAnUncachedScheme() {
        val scheme = RecordingScheme()
        val config = PrismMotionConfig(enabled = true, scheme = scheme)
        val first = factories<Float>(config)
        first.forEachIndexed { index, spec ->
            assertFalse(spec is SnapSpec<*>)
            assertSame(scheme.produced[index], spec)
        }
        repeat(3) {
            factories<Float>(config).forEachIndexed { index, spec -> assertSame(first[index], spec) }
        }
        assertArrayEquals(IntArray(6) { 1 }, scheme.calls)
    }

    @Test
    fun expressiveEffectsHaveDistinctNonSnapSpeeds() {
        // 默认预览/测试兜底无需 Android 或主题；正式 Provider 的读取仍在组合层。
        val config = PrismMotionConfig(enabled = true)
        assertDistinctSpeeds(listOf(config.fastEffects(), config.defaultEffects(), config.slowEffects()))
    }

    @Test
    fun expressiveSpatialHaveDistinctNonSnapSpeeds() {
        val config = PrismMotionConfig(enabled = true, scheme = MotionScheme.expressive())
        assertDistinctSpeeds(listOf(config.fastSpatial(), config.defaultSpatial(), config.slowSpatial()))
    }

    @Test
    fun standardEffectsHaveDistinctNonSnapSpeeds() {
        val config = PrismMotionConfig(enabled = true, scheme = MotionScheme.standard())
        assertDistinctSpeeds(listOf(config.fastEffects(), config.defaultEffects(), config.slowEffects()))
    }

    @Test
    fun standardSpatialHaveDistinctNonSnapSpeeds() {
        val config = PrismMotionConfig(enabled = true, scheme = MotionScheme.standard())
        assertDistinctSpeeds(listOf(config.fastSpatial(), config.defaultSpatial(), config.slowSpatial()))
    }

    private fun assertDistinctSpeeds(specs: List<FiniteAnimationSpec<Float>>) {
        specs.forEach { spec ->
            assertFalse(spec is SnapSpec<*>)
            val vector = spec.vectorize(Float.VectorConverter)
            assertTrue(vector.getDurationNanos(AnimationVector1D(0f), AnimationVector1D(1f), AnimationVector1D(0f)) > 0L)
        }
        // 仅检查公开实例/相等性可区分，不反推参数，也不把实测时长或手感写死为单测常量。
        specs.forEachIndexed { index, spec ->
            specs.drop(index + 1).forEach { other ->
                assertNotSame(spec, other)
                assertNotEquals(spec, other)
            }
        }
    }

    @Test
    fun disabledFactoriesAlsoKeepStableInstances() {
        val config = PrismMotionConfig(enabled = false)
        val first = factories<Float>(config)
        factories<Float>(config).forEachIndexed { index, spec -> assertSame(first[index], spec) }
    }

    @Test
    fun cachedFactoriesVectorizeForFloatAndIntOffset() {
        listOf(false, true).forEach { enabled ->
            val config = PrismMotionConfig(enabled)
            val floats = factories<Float>(config)
            factories<IntOffset>(config).forEachIndexed { index, spec ->
                assertSame(floats[index], spec)
                val converter = IntOffset.VectorConverter
                val vector = spec.vectorize(converter)
                val start = converter.convertToVector(IntOffset.Zero)
                val end = converter.convertToVector(IntOffset(120, -240))
                val velocity = converter.convertToVector(IntOffset.Zero)
                val duration = vector.getDurationNanos(start, end, velocity)
                if (enabled) assertTrue(duration > 0L) else assertEquals(0L, duration)
                val reached = converter.convertFromVector(vector.getValueFromNanos(duration, start, end, velocity))
                assertEquals(IntOffset(120, -240), reached)
            }
        }
    }

    @Test
    fun retainedTweenOverloadsPreserveTimingAndSnapGate() {
        val enabled = PrismMotionConfig(enabled = true)
        val timed = enabled.tween<Float>(PrismMotion.Standard, PrismMotion.StaggerStep) as TweenSpec<*>
        assertEquals(PrismMotion.Standard, timed.durationMillis)
        assertEquals(PrismMotion.StaggerStep, timed.delay)
        assertEquals(PrismMotion.StandardEasing, timed.easing)
        val explicit = enabled.tween<Float>(PrismMotion.Quick, PrismMotion.Accelerate) as TweenSpec<*>
        assertEquals(PrismMotion.Quick, explicit.durationMillis)
        assertEquals(PrismMotion.Accelerate, explicit.easing)
        val disabled = PrismMotionConfig(enabled = false)
        assertTrue(disabled.tween<Float>(PrismMotion.Standard, PrismMotion.StaggerStep) is SnapSpec<*>)
        assertTrue(disabled.tween<Float>(PrismMotion.Quick, PrismMotion.Accelerate) is SnapSpec<*>)
    }

    @Test
    fun sheetSpringKeepsCriticalDampingAndOriginalStiffness() {
        val spring = PrismSpec.sheetIn as SpringSpec<Float>
        assertEquals(1f, spring.dampingRatio, 0f)
        assertEquals(420f, spring.stiffness, 0f)
        assertTrue(PrismMotionConfig(false).spec(spring) is SnapSpec<*>)
    }

    @Test
    fun existingSpecWrapperPreservesIdentityOrSnaps() {
        val original = PrismSpec.pressDown
        assertSame(original, PrismMotionConfig(enabled = true).spec(original))
        assertTrue(PrismMotionConfig(enabled = false).spec(original) is SnapSpec<*>)
    }

    @Test
    fun repeatingSpecsKeepOriginalPeriodsLinearEasingAndRestartMode() {
        val config = PrismMotionConfig(true)
        listOf(
            config.shimmerSpec to 1500, config.refreshRotationSpec to 900,
            config.brandScanSpec to 3200, config.loadingRotationSpec to 4666,
        ).forEach { (spec, duration) ->
            val tween = spec.animation as TweenSpec<*>
            assertEquals(duration, tween.durationMillis)
            assertEquals(0, tween.delay)
            assertSame(LinearEasing, tween.easing)
            assertEquals(RepeatMode.Restart, spec.repeatMode)
        }
    }

    @Test
    fun repeatingSpecsAndNativeLoadingMorphAreCached() {
        val config = PrismMotionConfig(true)
        repeat(4) {
            assertSame(config.shimmerSpec, config.shimmerSpec)
            assertSame(config.refreshRotationSpec, config.refreshRotationSpec)
            assertSame(config.brandScanSpec, config.brandScanSpec)
            assertSame(config.loadingRotationSpec, config.loadingRotationSpec)
            assertSame(config.loadingMorphSpec, config.loadingMorphSpec)
        }
    }

    @Test
    fun loadingMorphPreservesPinnedMaterial150ParametersIncludingOvershootThreshold() {
        val config = PrismMotionConfig(true)
        val spring = config.loadingMorphSpec as SpringSpec<Float>
        assertEquals(0.6f, spring.dampingRatio, 0f)
        assertEquals(200f, spring.stiffness, 0f)
        assertEquals(0.1f, spring.visibilityThreshold!!, 0f)
        assertEquals(650L, PrismMotion.LoadingMorphInterval)
    }

    @Test
    fun disabledConfigSnapsLoadingMorphAndRejectsEveryInfiniteSpec() {
        val config = PrismMotionConfig(false)
        assertTrue(config.loadingMorphSpec is SnapSpec<*>)
        assertSame(config.loadingMorphSpec, config.loadingMorphSpec)
        listOf(
            { config.shimmerSpec }, { config.refreshRotationSpec },
            { config.brandScanSpec }, { config.loadingRotationSpec },
        ).forEach { factory -> assertTrue(runCatching { factory() }.exceptionOrNull() is IllegalStateException) }
    }
}
