package com.union.campus.ui.prism

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** 只在仍有可见/退场消费者时保留循环；最后一个节点离开后停止驱动。 */
@Stable
internal class PrismLoopConsumers {
    var count by mutableIntStateOf(0)
        private set

    fun attach() { count++ }
    fun detach() {
        check(count > 0)
        count--
    }
}

@Composable
internal fun TrackPrismLoopConsumer(consumers: PrismLoopConsumers) {
    DisposableEffect(consumers) {
        consumers.attach()
        onDispose { consumers.detach() }
    }
}
