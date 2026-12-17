package com.elastic.workstation.ai

import com.elastic.workstation.model.AppSettings
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class AiException(message: String) : Exception(message)

object AiClient {

    fun generateReport(settings: AppSettings, dayText: String): String {
        val baseUrl = settings.aiBaseUrl.trim().trimEnd('/')
        val key = settings.aiKey.trim()
        if (baseUrl.isEmpty()) throw AiException("请先在设置中填写 API Base URL")
        if (key.isEmpty()) throw AiException("请先在设置中填写 API Key")
        val model = settings.aiModel.trim().ifEmpty { "deepseek-chat" }

        val body = JSONObject().apply {
            put("model", model)
            put("temperature", 0.7)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put(
                        "content",
                        "你是一位温和、务实的学习与生活状态教练，擅长用简短、可执行的中文建议帮助用户调整节奏。" +
                            "你会根据用户的模式记录和身心状态给出具体的复盘和下一步行动。" +
                            "不要编造数据之外的信息，不做医疗诊断。"
                    )
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", buildUserPrompt(dayText))
                })
            })
        }

        val conn = (URL("$baseUrl/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $key")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val respText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(respText).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                throw AiException("AI 请求失败（HTTP $code）" + (msg?.let { "：$it" } ?: ""))
            }
            val content = JSONObject(respText)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
                .trim()
            if (content.isEmpty()) throw AiException("AI 返回内容为空")
            return content
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("AI 请求失败：${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn.disconnect()
        }
    }

    private fun buildUserPrompt(dayText: String): String =
        "下面是我今天的模式记录和身心状态数据，请生成日报：\n\n$dayText\n\n" +
            "请按以下结构用中文输出（总字数 200~300 字，可分点）：\n" +
            "1. 今日整体状态（1-2 句）\n" +
            "2. 做得好与需要留意的地方（各 1 条）\n" +
            "3. 明天的 3 个具体建议\n" +
            "只依据上面的数据，不要编造。"
}
