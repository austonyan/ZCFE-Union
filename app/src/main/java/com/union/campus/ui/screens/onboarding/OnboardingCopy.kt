package com.union.campus.ui.screens.onboarding

/** 引导页内跨步骤复用的短文案，避免同义字面量在不同页面漂移。 */
internal object OnboardingCopy {
    const val StudentNumberRequired = "请输入学号"
    const val MobileNumberRequired = "请输入手机号"
    const val JwPasswordRequired = "请输入教务密码"
    const val ShowerPasswordRequired = "请输入洗浴密码"
    const val SkipBinding = "稍后绑定"

    val StepLabels = listOf("欢迎", "教务", "学习通", "洗浴", "电费")
}
