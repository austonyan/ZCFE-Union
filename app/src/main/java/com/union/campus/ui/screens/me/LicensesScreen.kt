package com.union.campus.ui.screens.me

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Inbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.union.campus.R
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 开源许可页的读取状态：读取中 / 有库 / 空库 / 读取失败。 */
private sealed interface LicensesLoadState {
    data object Loading : LicensesLoadState
    data class Ready(val libs: Libs) : LicensesLoadState
    data object Empty : LicensesLoadState
    data object Failed : LicensesLoadState
}

/**
 * 开源许可：AboutLibraries 在构建期收集依赖与许可证，运行时只读生成的资源。
 * 列表本身自带库详情（许可证全文、项目主页），点击条目即可查看。
 *
 * 这里不用 `produceLibraries`：它内部直接 `Libs.Builder().withJson(...).build()`，
 * 读取资源或解析 JSON 抛出的异常没有错误通道会直接冒泡。改为自行读取并解析，
 * 以便把「读取失败」和「库列表为空」显式落到错误态 / 空态，正常有库时仍交给
 * [LibrariesContainer] 渲染，行为不变。
 */
// 例外登记（P12/D8）：第三方 LibrariesContainer 内部边距待真机核对，本页外层不加横向边距。
@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        subtitle = "第三方库与许可证 · 含 MiSans 字体（© Xiaomi Inc.）",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        val resources = LocalResources.current
        val motion = rememberPrismMotion()
        var state by remember { mutableStateOf<LicensesLoadState>(LicensesLoadState.Loading) }

        LaunchedEffect(resources) {
            state = try {
                val libs = withContext(Dispatchers.IO) {
                    val json = resources.openRawResource(R.raw.aboutlibraries)
                        .bufferedReader()
                        .use { it.readText() }
                    Libs.Builder().withJson(json).build()
                }
                if (libs.libraries.isEmpty()) LicensesLoadState.Empty else LicensesLoadState.Ready(libs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 资源缺失或 JSON 解析失败：没有可重试的读取入口，只给出错误说明，不臆造重试动作。
                LicensesLoadState.Failed
            }
        }

        // 读取完成时列表淡入、骨架淡出，不再让整页"啪"地换掉。
        Crossfade(
            targetState = state,
            animationSpec = motion.defaultEffects(),
            label = "licenses-state",
        ) { current ->
            when (current) {
                LicensesLoadState.Loading -> LicensesSkeleton(
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
                LicensesLoadState.Failed -> Box(
                    Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    PrismErrorState(message = "读取开源许可失败")
                }
                LicensesLoadState.Empty -> Box(
                    Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    NullStatus(
                        icon = Lucide.Inbox,
                        title = "暂无开源许可",
                    )
                }
                is LicensesLoadState.Ready -> LibrariesContainer(
                    libraries = current.libs,
                    modifier = Modifier.fillMaxSize().padding(padding),
                )
            }
        }
    }
}

/**
 * 开源许可加载骨架：贴合 [LibrariesContainer] 的分组列表——分组头 + 若干条目行（库名 + 版本 / 许可）。
 * 外层不含横向边距时由 [SkeletonPage] 补 PrismSpace.Page。
 */
@Composable
private fun LicensesSkeleton(modifier: Modifier = Modifier) {
    SkeletonPage(modifier = modifier, horizontalPadding = PrismSpace.Page) {
        // 第一个许可分组头 + 四条库条目。
        SkeletonTextLines(lines = 1)
        repeat(4) {
            SkeletonRow(leading = false, lines = 2)
        }
        // 第二个分组头 + 三条库条目。
        SkeletonTextLines(lines = 1)
        repeat(3) {
            SkeletonRow(leading = false, lines = 2)
        }
    }
}
