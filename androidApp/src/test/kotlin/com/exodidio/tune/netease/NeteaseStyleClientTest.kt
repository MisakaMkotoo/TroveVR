package com.exodidio.tune.netease

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class NeteaseStyleClientTest {
    @Test
    fun parseStyleRatioHandlesBothIntegerAndFractionPercentages() {
        assertEquals(55, NeteaseStyleClient.parseStyleRatio("55"))
        assertEquals(1, NeteaseStyleClient.parseStyleRatio("1"))
        assertEquals(55, NeteaseStyleClient.parseStyleRatio("0.55"))
        assertEquals(6, NeteaseStyleClient.parseStyleRatio("6%"))
        assertEquals(0, NeteaseStyleClient.parseStyleRatio("0"))
        assertEquals(0, NeteaseStyleClient.parseStyleRatio(null))
    }

    @Test
    fun parseStylePreferencePayloadPreservesOnePercentWithoutMultiplyingByHundred() {
        val rawJson = """
            {
              "code": 200,
              "data": {
                "tagPreferenceVos": [
                  {"tagId": 101, "tagName": "二次元", "ratio": 55},
                  {"tagId": 102, "tagName": "流行", "ratio": 34},
                  {"tagId": 103, "tagName": "摇滚", "ratio": 6},
                  {"tagId": 104, "tagName": "原声带", "ratio": 4},
                  {"tagId": 105, "tagName": "电子", "ratio": 1}
                ],
                "tags": [
                  {
                    "tagId": 101,
                    "tagName": "二次元",
                    "enName": "ACG",
                    "childrenTags": [
                      {"tagId": 1011, "tagName": "J-Pop", "enName": "Japanese Pop", "level": 2}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val root = Json.parseToJsonElement(rawJson).jsonObject
        val payload = NeteaseStyleClient.parseStylePreferencePayload(root)

        assertEquals(listOf(55, 34, 6, 4, 1), payload.preferences.map { it.ratio })
        assertEquals("二次元", payload.preferences.first().tagName)
        assertEquals("电子", payload.preferences.last().tagName)
        assertEquals(1, payload.tags.size)
        assertEquals("J-Pop", payload.tags.first().children.first().tagName)
    }

    @Test
    fun parseStyleListPayloadParsesNestedThreeLevelTree() {
        val rawJson = """
            {
              "code": 200,
              "data": [
                {
                  "tagId": 1,
                  "tagName": "流行",
                  "enName": "Pop",
                  "level": 1,
                  "childrenTags": [
                    {
                      "tagId": 10,
                      "tagName": "华语流行",
                      "enName": "C-Pop",
                      "level": 2,
                      "childrenTags": [
                        {"tagId": 100, "tagName": "国语流行", "enName": "Mandopop", "level": 3}
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val root = Json.parseToJsonElement(rawJson).jsonObject
        val tree = NeteaseStyleClient.parseStyleListPayload(root)

        assertEquals(1, tree.size)
        assertEquals("流行", tree[0].tagName)
        assertEquals("华语流行", tree[0].children[0].tagName)
        assertEquals("国语流行", tree[0].children[0].children[0].tagName)
    }
}
