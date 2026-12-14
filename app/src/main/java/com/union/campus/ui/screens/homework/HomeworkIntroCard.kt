package com.union.campus.ui.screens.homework

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.subheadlineStyle

/**
 * 学习通介绍卡：登录页说明卡与未绑定引导卡共用同一规格（P27 合并原两份手写实现）。
 *
 * 统一规格：Hero 圆角（[PrismShapeRole.Hero]）+ [PrismSpace.CardHero] 内边距 +
 * 标题 [headlineStyle]；标题到说明 6dp、说明到动作 [PrismSpace.Item]（12dp）。
 * 文案与动作由调用方传入：登录页的只读承诺行、绑定卡的整行登录按钮位置不变。
 */
@Composable
internal fun HomeworkIntroCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    footnote: String? = null,
    action: @Composable () -> Unit,
) {
    val content = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer)
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        corner = PrismShapeRole.Hero,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(PrismSpace.CardHero),
    ) {
        Text(title, style = headlineStyle(), color = content)
        Spacer(Modifier.height(6.dp))
        Text(body, style = subheadlineStyle(), color = content)
        if (!footnote.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(footnote, style = footnoteStyle(), color = content)
        }
        Spacer(Modifier.height(PrismSpace.Item))
        action()
    }
}
