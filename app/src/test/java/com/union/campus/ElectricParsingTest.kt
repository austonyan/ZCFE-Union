package com.union.campus

import com.union.campus.data.remote.electric.swaeInnerBody
import com.union.campus.data.repo.selectElectricMod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 完美校园网关响应回归测试。
 *
 * 外层是 `{"code_":0,"body":"{\"result\":\"0\",...}"}`，body 为转义后的 JSON 字符串。
 * 旧实现用 `toString().removeSurrounding("\"")`，内层引号仍是 `\"`，导致
 * “园区/楼栋/楼层/房间”全部加载失败并提示“数据源返回异常”。
 */
class ElectricParsingTest {

    @Test
    fun unwrapsEscapedGatewayBody() {
        val outer = Json.parseToJsonElement(
            """{"code_":0,"sign":"X","result_":"true","body":"{\"result\":\"0\",\"ver\":3,\"data\":[{\"id\":101,\"name\":\"航空港区\"}],\"message\":\"操作成功\"}"}""",
        ).jsonObject

        val inner = swaeInnerBody(outer)

        assertEquals("0", (inner["result"] as? JsonPrimitive)?.content)
        assertEquals("101", inner["data"]!!.jsonArray[0].jsonObject["id"]!!.jsonPrimitive.content)
        assertEquals("航空港区", inner["data"]!!.jsonArray[0].jsonObject["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun unwrapsNestedListBody() {
        val outer = Json.parseToJsonElement(
            """{"code_":0,"body":"{\"result\":\"0\",\"data\":[{\"id\":39,\"name\":\"学生公寓D09\"}]}"}""",
        ).jsonObject

        val list = swaeInnerBody(outer)["data"]!!.jsonArray
        assertEquals("学生公寓D09", list[0].jsonObject["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun selectsElectricModuleDespiteMisspelledType() {
        // 实测 h5_getstuindexpage 中字段是 bussnesstype（少一个 i），
        // 旧代码只认 businesstype，导致 modlist 被过滤空、整页显示“暂无电量数据”。
        val body = Json.parseToJsonElement(
            """{"result":"0","modlist":[{"bussnesstype":0,"odd":239.51,"price":"0.56","devicename":"DDH1351多用户电表","weekuselist":[{"date":"11-07","use":4}],"monthuselist":[{"yearmonth":"2026.11","monthuse":49.6}]}]}""",
        ).jsonObject

        val mod = selectElectricMod(body)

        assertNotNull(mod)
        assertEquals("239.51", (mod!!["odd"] as? JsonPrimitive)?.content)
        assertEquals("0.56", (mod["price"] as? JsonPrimitive)?.content)
        assertEquals("49.6", (mod["monthuselist"]!!.jsonArray[0].jsonObject["monthuse"] as? JsonPrimitive)?.content)
    }

    @Test
    fun noElectricModuleWhenOnlyColdOrHotWaterPresent() {
        // businesstype=1（冷水）/2（热水）不是电费模块。旧实现会回退到首条并把它当电费，
        // 从而读到错误的余额/用量；修复后无电费模块应返回 null，交给无余额分支。
        val body = Json.parseToJsonElement(
            """{"result":"0","modlist":[
                {"businesstype":1,"odd":12.3,"devicename":"冷水表"},
                {"businesstype":2,"odd":45.6,"devicename":"热水表"}
            ]}""",
        ).jsonObject

        assertNull(selectElectricMod(body))
    }

    @Test
    fun untypedSingleModuleStillMatches() {
        // 单模块且无类型字段时，空串命中电费分支，不因去掉回退而失效。
        val body = Json.parseToJsonElement(
            """{"result":"0","modlist":[{"odd":239.51,"devicename":"DDH1351多用户电表"}]}""",
        ).jsonObject

        val mod = selectElectricMod(body)
        assertNotNull(mod)
        assertEquals("239.51", (mod!!["odd"] as? JsonPrimitive)?.content)
    }
}