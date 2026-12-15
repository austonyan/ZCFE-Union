package com.union.campus

import com.union.campus.data.repo.Parse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** [Parse.strOrNull] / [Parse.strTrimmed] 标量取值口径回归。 */
class ParseScalarTest {

    private fun obj(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

    @Test
    fun fallsBackToNextKeyWhenEarlierKeyIsBlankOrMissing() {
        val o = obj("""{"a":"  ","c":" value "}""")
        assertEquals("value", Parse.strOrNull(o, "a", "missing", "c"))
        assertEquals("value", Parse.strTrimmed(o, "a", "missing", "c"))
    }

    @Test
    fun skipsJsonNullAndFallsBackToNextKey() {
        val o = obj("""{"a":null,"b":"x"}""")
        assertEquals("x", Parse.strOrNull(o, "a", "b"))
        assertNull(Parse.strOrNull(o, "a"))
        assertEquals("", Parse.strTrimmed(o, "a"))
    }

    @Test
    fun skipsSpacedNullLiteralAfterTrim() {
        val o = obj("""{"a":" null ","b":" y "}""")
        assertEquals("y", Parse.strOrNull(o, "a", "b"))
        assertNull(Parse.strOrNull(o, "a"))
    }

    @Test
    fun uppercaseNullIsReturnedAsIs() {
        // 「恰为 null 字面」是大小写敏感的：trim 后非小写的 NULL/Null 不跳过、原样返回。
        val o = obj("""{"a":"NULL","b":"Null"}""")
        assertEquals("NULL", Parse.strOrNull(o, "a", "b"))
        assertEquals("Null", Parse.strOrNull(obj("""{"a":" Null "}"""), "a"))
    }

    @Test
    fun zeroAndFalseAreValidScalarsAndNotSkipped() {
        assertEquals("0", Parse.strOrNull(obj("""{"a":0,"b":"x"}"""), "a", "b"))
        assertEquals("false", Parse.strOrNull(obj("""{"a":false,"b":"x"}"""), "a", "b"))
        assertEquals("0", Parse.strOrNull(obj("""{"a":"0"}"""), "a"))
        assertEquals("false", Parse.strOrNull(obj("""{"a":"false"}"""), "a"))
    }

    @Test
    fun trimsScalarValueAndSkipsNonScalars() {
        val o = obj("""{"a":{"nested":1},"b":[1,2],"c":"  hi  "}""")
        assertEquals("hi", Parse.strOrNull(o, "a", "b", "c"))
    }

    @Test
    fun returnsNullWhenNoUsableScalar() {
        val o = obj("""{"a":" ","b":null}""")
        assertNull(Parse.strOrNull(o, "a", "b", "missing"))
        assertEquals("", Parse.strTrimmed(o, "a", "b", "missing"))
    }
}
