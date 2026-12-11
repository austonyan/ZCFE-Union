package com.union.campus.domain

/** 缺记录与解析失败不同；真实 0 是正常数值。所有余额、用量、电价入口复用此解析器。 */
sealed interface ElectricNumber {
    data class Value(val value: Double) : ElectricNumber
    data object Missing : ElectricNumber
    data object Invalid : ElectricNumber

    val valueOrNull: Double? get() = (this as? Value)?.value
}

object ElectricNumbers {
    // 只接收纯十进制数和合法三位千分组；不接受单位、NaN/Infinity、随意去逗号后的畸形数。
    private val decimal = Regex("[+-]?(?:(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]+)?|\\.[0-9]+)")

    fun parse(text: String?): ElectricNumber {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return ElectricNumber.Missing
        if (!decimal.matches(raw)) return ElectricNumber.Invalid
        val value = raw.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: return ElectricNumber.Invalid
        return ElectricNumber.Value(if (value == 0.0) 0.0 else value)
    }

    fun value(text: String?): Double? = parse(text).valueOrNull
}
