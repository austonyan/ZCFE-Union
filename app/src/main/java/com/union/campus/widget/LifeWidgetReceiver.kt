package com.union.campus.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * 电费 + 洗浴小组件入口：系统的 APPWIDGET_UPDATE（放置、手动刷新、updatePeriodMillis）
 * 都走这里，Glance 按需跑 [LifeWidget.provideGlance] 重建 RemoteViews。
 * Manifest 里 exported=false：APPWIDGET_UPDATE 是系统定向广播，非导出也能收到。
 */
class LifeWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = LifeWidget()
}