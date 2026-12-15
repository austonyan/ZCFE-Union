package com.union.campus

import com.union.campus.core.boolOrNull
import com.union.campus.core.intOrNull
import com.union.campus.core.text
import com.union.campus.core.textOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class JsonTextTest {

    private fun obj(text: String) = Json.parseToJsonElement(text).jsonObject

    @Test
    fun scalarThreeForms() {
        val body = obj("""{"s":"abc","n":42,"b":true}""")
        assertEquals("abc", body.textOrNull("s"))
        assertEquals("42", body.textOrNull("n"))
        assertEquals("true", body.textOrNull("b"))
    }

    @Test
    fun jsonNullReturnsNull() {
        val body = obj("""{"a":null}""")
        assertNull(body.textOrNull("a"))
        assertEquals("", body.text("a"))
        assertEquals("fallback", body.text("a", default = "fallback"))
        assertNull(body.intOrNull("a"))
        assertNull(body.boolOrNull("a"))
    }

    @Test
    fun objectAndArrayValuesReturnNull() {
        val body = obj("""{"o":{"b":1},"arr":[1,2]}""")
        assertNull(body.textOrNull("o"))
        assertNull(body.textOrNull("arr"))
        assertNull(body.intOrNull("o"))
        assertNull(body.boolOrNull("o"))
    }

    @Test
    fun stringNullLiteralIsReturnedAsIs() {
        val body = obj("""{"a":"null"}""")
        assertEquals("null", body.textOrNull("a"))
        assertEquals("null", body.text("a"))
    }

    @Test
    fun boolOrNullStrictStringForms() {
        assertNull(obj("""{"a":"True"}""").boolOrNull("a"))
        assertEquals(true, obj("""{"a":"true"}""").boolOrNull("a"))
        assertEquals(false, obj("""{"a":"false"}""").boolOrNull("a"))
        assertTrue(obj("""{"a":true}""").boolOrNull("a") == true)
        assertFalse(obj("""{"a":false}""").boolOrNull("a") == true)
    }

    @Test
    fun intOrNullAndMissing() {
        val body = obj("""{"n":42,"s":"7"}""")
        assertEquals(42, body.intOrNull("n"))
        assertEquals(7, body.intOrNull("s"))
        assertNull(body.intOrNull("missing"))
        assertNull(body.textOrNull("missing"))
        assertEquals("", body.text("missing"))
    }
}
