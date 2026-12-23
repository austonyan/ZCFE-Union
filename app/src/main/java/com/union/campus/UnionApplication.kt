package com.union.campus

import android.app.Application
import com.union.campus.di.ServiceLocator
import com.union.campus.work.ClassReminderWorker
import com.union.campus.work.ExamReminderWorker
import com.union.campus.work.JwChangeWorker
import com.union.campus.work.ReminderWorker
import com.union.campus.work.UnionNotifications
import com.union.campus.work.UpdateCheckWorker
import com.union.campus.work.XxtHomeworkWorker
import com.union.campus.widget.UnionWidgetRefreshWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UnionApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        UnionApplicationHolder.init(this)
        UnionNotifications.ensureChannel(this)
        UnionNotifications.ensureUpdateChannel(this)
        applicationScope.launch {
            // 三套凭证各自恢复：一个模块恢复失败不能连累其它模块
            // 先恢复本地洗浴会话，前台路由需要据此决定是否暂存通知深链。
            runCatching { ServiceLocator.showerRepository.restore() }
            runCatching { ServiceLocator.jwRepository.restoreSession() }
            runCatching { ServiceLocator.electricRepository.restore() }
            runCatching { ServiceLocator.xxtRepository.restoreSession() }
            ReminderWorker.schedule(this@UnionApplication)
            ClassReminderWorker.schedule(this@UnionApplication)
            ExamReminderWorker.schedule(this@UnionApplication)
            XxtHomeworkWorker.schedule(this@UnionApplication)
            JwChangeWorker.schedule(this@UnionApplication)
            // 自动检查更新：按用户间隔保底排一个周期任务（关闭时取消）；失败不影响启动。
            runCatching { UpdateCheckWorker.ensureScheduled(this@UnionApplication) }
            // 小组件兜底刷新：无已放置实例时是 no-op，白挂一个周期任务的成本可忽略
            UnionWidgetRefreshWorker.schedule(this@UnionApplication)
        }
    }
}
