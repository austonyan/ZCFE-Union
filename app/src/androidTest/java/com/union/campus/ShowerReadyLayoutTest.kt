package com.union.campus

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.union.campus.core.crypto.ShowerCrypto
import com.union.campus.data.store.CredentialStore
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerSessionState
import com.union.campus.ui.screens.life.ShowerScreen
import com.union.campus.ui.theme.UnionTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * 洗浴 ready 态回归：各区块必须竖向顺排。
 *
 * 背景：页面状态切换用的 AnimatedContent，其内容层是层叠容器而不是 Column，
 * 一旦把「提示行 / 设备标题 / 预约按钮 / 设备网格」直接放进 when 分支，
 * 它们会叠在同一位置（v0.3.2 的「预约按钮从卡片后露出」）。
 * 这里构造洗浴缓存（区域/设备）并用本地桩服务补齐学校/校区/楼栋，
 * 逐对比较上下相邻区块的边界，防止再退化。
 */
@RunWith(AndroidJUnit4::class)
class ShowerReadyLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val orgId = "shower-layout-org"
    private val orgAreaId = "shower-layout-org-area"
    private val buildingId = "shower-layout-building"
    private val areaId = "shower-layout-area"

    @Test
    fun showerReadySectionsStackWithoutOverlap() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ServiceLocator.init(ctx)
        val stub = ShowerStubServer(orgId, orgAreaId, buildingId, areaId)
        stub.start()

        val original: CredentialStore.Credentials = ServiceLocator.credentials.load()
        val settings = ServiceLocator.settings
        val originalSelection = runBlocking {
            arrayOf(
                settings.lastShowerOrgId.first(),
                settings.lastShowerOrgArea.first(),
                settings.lastShowerBuildingId.first(),
                settings.lastShowerBuilding.first(),
                settings.lastShowerAreaId.first(),
                settings.lastShowerArea.first(),
            )
        }
        val repo = ServiceLocator.showerRepository
        val sessionKey = repo.sessionFileKey
        val originalSession = ServiceLocator.entities.read(sessionKey, ShowerSessionState.serializer())
        ServiceLocator.entities.remove(sessionKey)

        ServiceLocator.credentials.save(
            original.copy(
                showerToken = "layout-stub-session",
                showerServiceHost = "http://localhost:${stub.port}",
            ),
        )
        ServiceLocator.entities.write(
            "shower.areas.$orgAreaId",
            ListSerializer(ShowerArea.serializer()),
            listOf(
                ShowerArea(
                    id = areaId,
                    name = "东区",
                    idleNum = 2,
                    totalNum = 4,
                    queueNum = 0,
                    buildingId = buildingId,
                    floor = "1",
                ),
            ),
        )
        ServiceLocator.entities.write(
            "shower.devices.$areaId",
            ListSerializer(ShowerDevice.serializer()),
            listOf(
                ShowerDevice(uuid = "dev-101", name = "101", state = 0, needReserve = true),
                ShowerDevice(uuid = "dev-102", name = "102", state = 0, needReserve = true),
                ShowerDevice(uuid = "dev-103", name = "103", state = 1, remainingText = "12:34"),
                ShowerDevice(uuid = "dev-104", name = "104", state = 2, remainingText = "03:45"),
            ),
        )
        repo.restore()

        try {
            composeRule.setContent {
                UnionTheme {
                    ShowerScreen(
                        onBack = {},
                        onOpenWallet = {},
                        onOpenDevice = { _, _ -> },
                        onOpenSession = {},
                    )
                }
            }
            composeRule.waitUntil(15_000) {
                composeRule.onAllNodesWithText("设备", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText("101", useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()

            // 位置卡、统计行与设备区必须自上而下顺排；同排标签/设备卡不参与纵向比较。
            composeRule.onNodeWithText("空闲 2/4", useUnmergedTree = true).fetchSemanticsNode()
            val order = listOf(
                "洗浴位置",
                "1层 东区",
                "空闲 2",
                "设备",
                "101",
            )
            val measured = order.map { title ->
                title to composeRule.onNodeWithText(title, useUnmergedTree = true)
                    .getUnclippedBoundsInRoot()
            }
            val report = measured.joinToString("\n") { (t, b) -> "$t top=${b.top} bottom=${b.bottom}" }

            captureScreenshot("shower-ready-layout.png")

            measured.drop(1).forEachIndexed { i, (title, b) ->
                val above = measured[i]
                assertTrue(
                    "$title 应排在 ${above.first} 下方，实际与它重叠：\n$report",
                    b.top >= above.second.bottom - 1.dp,
                )
            }
        } finally {
            ServiceLocator.credentials.save(original)
            runBlocking {
                settings.setShowerSelection(
                    originalSelection[0],
                    originalSelection[1],
                    originalSelection[2],
                    originalSelection[3],
                    originalSelection[4],
                    originalSelection[5],
                )
            }
            ServiceLocator.entities.remove("shower.areas.$orgAreaId")
            ServiceLocator.entities.remove("shower.devices.$areaId")
            if (originalSession != null) {
                ServiceLocator.entities.write(sessionKey, ShowerSessionState.serializer(), originalSession.data)
            } else {
                ServiceLocator.entities.remove(sessionKey)
            }
            stub.close()
        }
    }

    /**
     * 留存截图证据，便于人工复核洗浴页无重叠。
     *
     * 写到 /sdcard/Download（公共目录）而不是应用外部目录：connected test 跑完
     * 会卸载目标 APK，应用私有目录会随包数据一起被清掉。
     */
    private fun captureScreenshot(baseName: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // 文件名带时间戳：MediaStore 会把同名文件视为同一行，重复运行时避免唯一约束冲突。
        val name = baseName.removeSuffix(".png") + "-${System.currentTimeMillis()}.png"
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            val resolver = instrumentation.targetContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建截图条目 $name")
            resolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: error("无法写入截图 $name")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } finally {
            bitmap.recycle()
        }
        println("ShowerReadyLayoutTest screenshot: /sdcard/Download/$name")
    }
}

/**
 * 极简洗浴接口桩：所有请求都返回同一条「学校/校区/楼栋/区域」数据。
 * 列表接口的解析键互不冲突，同一条记录可同时满足 orgs / orgAreas / buildings。
 * 设备与区域走本地缓存，不经过这里。
 */
private class ShowerStubServer(
    private val orgId: String,
    private val orgAreaId: String,
    private val buildingId: String,
    private val areaId: String,
) : AutoCloseable {
    private val socket = ServerSocket(0, 50)
    val port: Int get() = socket.localPort
    private var worker: Thread? = null
    private val responses = mutableMapOf<String, ByteArray>()

    fun start() {
        worker = thread(isDaemon = true, name = "shower-stub-http") { loop() }
    }

    private fun loop() {
        while (!socket.isClosed) {
            try {
                socket.accept().use { conn ->
                    val reader = conn.getInputStream().bufferedReader(Charsets.UTF_8)
                    val requestLine = reader.readLine() ?: return@use
                    val path = requestLine.split(' ').getOrNull(1).orEmpty()
                    val response = responses.getOrPut(path) { envelope(path) }
                    var length = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.startsWith("Content-Length:", ignoreCase = true)) {
                            length = line.substringAfter(':').trim().toIntOrNull() ?: 0
                        }
                    }
                    var remaining = length
                    val buffer = CharArray(2048)
                    while (remaining > 0) {
                        val n = reader.read(buffer, 0, minOf(buffer.size, remaining))
                        if (n < 0) break
                        remaining -= n
                    }
                    val head = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/json; charset=utf-8\r\n" +
                        "Content-Length: ${response.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    conn.getOutputStream().apply {
                        write(head.toByteArray(Charsets.UTF_8))
                        write(response)
                        flush()
                    }
                }
            } catch (_: Exception) {
                if (socket.isClosed) return
            }
        }
    }

    private fun envelope(path: String): ByteArray {
        val item = buildJsonObject {
            put("org_id", orgId)
            put("org_name", "测试学校")
            put("org_area_id", orgAreaId)
            put("org_area_name", "测试校区")
            put("building_id", buildingId)
            put("building_name", "1号楼")
            put("floor", "1")
            put("device_area_id", areaId)
            put("device_area_name", "东区")
            put("idle_num", 2)
            put("total_num", 4)
            put("queue_num", 0)
        }
        val payload = when {
            path.endsWith("/selectDevicesByAreaId") -> JsonArray(
                listOf(
                    buildJsonObject {
                        put("device_key", "dev-101")
                        put("device_name", "101")
                        put("running_status", 0)
                        put("need_reserve", "1")
                    },
                    buildJsonObject {
                        put("device_key", "dev-102")
                        put("device_name", "102")
                        put("running_status", 0)
                        put("need_reserve", "1")
                    },
                    buildJsonObject {
                        put("device_key", "dev-103")
                        put("device_name", "103")
                        put("running_status", 1)
                        put("remain_time", "12:34")
                    },
                    buildJsonObject {
                        put("device_key", "dev-104")
                        put("device_name", "104")
                        put("running_status", 2)
                        put("remain_time", "03:45")
                    },
                ),
            )
            path.endsWith("/getStateByDeviceType") -> buildJsonObject {
                put("userState", "normal")
                put("remainTime", 0)
            }
            path.endsWith("/getMyQueueInfo") -> buildJsonObject {}
            else -> JsonArray(listOf(item))
        }
        val inner = buildJsonObject {
            putJsonObject("header") { put("auth", "00000") }
            putJsonObject("data") {
                put("code", 200)
                put("data", payload)
            }
        }
        val envelope = buildJsonObject {
            putJsonObject("head") {}
            put("data", ShowerCrypto.desEncrypt(inner.toString()))
        }
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    override fun close() {
        socket.close()
        worker?.join(500)
    }
}
