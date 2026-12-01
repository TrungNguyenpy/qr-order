package com.qrorder.shift

import com.qrorder.auth.domain.UserRole
import com.qrorder.support.ApiTestClient.Companion.isError
import com.qrorder.support.ShiftIntegrationTestBase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** Mẫu ca (Q1: ADMIN và MANAGER quản lý). Tên duy nhất không phân biệt hoa thường; khóa lạc quan; audit. */
class ShiftTemplateIT : ShiftIntegrationTestBase() {

    private fun body(name: String, start: String = "06:00", end: String = "14:00") =
        mapOf("name" to name, "startTime" to start, "endTime" to end)

    @Test
    fun `manager and admin create templates, overnight flag follows end not after start, audit is written`() {
        val day = data(api.post("/api/v1/shift-templates", manager.accessToken, body("Ca sang")).andExpect(status().isCreated))
        assertEquals("06:00", day["startTime"].asText())
        assertEquals("14:00", day["endTime"].asText())
        assertEquals(false, day["overnight"].asBoolean())
        assertEquals(true, day["active"].asBoolean())

        val night = data(api.post("/api/v1/shift-templates", admin.accessToken, body("Ca dem", "23:00", "06:00")).andExpect(status().isCreated))
        assertEquals(true, night["overnight"].asBoolean())

        val audit = api.auditRows("SHIFT_TEMPLATE_CREATED")
        assertEquals(2, audit.size)
        assertEquals("shift_templates", audit[0]["entity_type"])
        assertEquals(manager.id, (audit[0]["actor_user_id"] as Number).toLong())
    }

    @Test
    fun `template name is unique ignoring case and surrounding spaces`() {
        createTemplate("Morning", "06:00", "14:00")
        api.post("/api/v1/shift-templates", manager.accessToken, body("  MORNING ")).isError(409, "SHIFT_TEMPLATE_NAME_TAKEN")
        assertEquals(1L, fx.count("SELECT count(*) FROM shift_templates"))
    }

    @Test
    fun `invalid input is rejected with 400`() {
        api.post("/api/v1/shift-templates", manager.accessToken, body("Ca", "08:00", "08:00")).isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shift-templates", manager.accessToken, body("   ")).isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shift-templates", manager.accessToken, mapOf("name" to "Ca")).isError(400, "VALIDATION_FAILED")
        assertEquals(0L, fx.count("SELECT count(*) FROM shift_templates"))
    }

    @Test
    fun `update changes the template, bumps version and rejects stale version and duplicate names`() {
        val a = createTemplate("Ca A", "06:00", "14:00")
        val b = createTemplate("Ca B", "14:00", "22:00")
        val id = a["id"].asLong()

        api.put("/api/v1/shift-templates/$id", manager.accessToken, body("Ca A moi", "07:00", "15:00") + ("version" to a["version"].asLong()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.name").value("Ca A moi"))
            .andExpect(jsonPath("$.data.startTime").value("07:00"))
            .andExpect(jsonPath("$.data.version").value(a["version"].asLong() + 1))

        api.put("/api/v1/shift-templates/$id", manager.accessToken, body("Ca A moi 2") + ("version" to a["version"].asLong()))
            .isError(409, "CONCURRENT_MODIFICATION")
        val current = fx.count("SELECT version FROM shift_templates WHERE id = $id")
        api.put("/api/v1/shift-templates/$id", manager.accessToken, body(" ca b ") + ("version" to current))
            .isError(409, "SHIFT_TEMPLATE_NAME_TAKEN")
        api.put("/api/v1/shift-templates/${b["id"].asLong()}", manager.accessToken, body("Ca B", "14:00", "14:00") + ("version" to 0))
            .isError(400, "VALIDATION_FAILED")
        api.put("/api/v1/shift-templates/999999", manager.accessToken, body("Khong co") + ("version" to 0)).isError(404, "RESOURCE_NOT_FOUND")
        assertEquals(1, api.auditRows("SHIFT_TEMPLATE_UPDATED").size)
    }

    @Test
    fun `deactivate and activate are idempotent, list hides inactive templates by default`() {
        val t = createTemplate("Ca tam", "06:00", "14:00")
        val id = t["id"].asLong()
        createTemplate("Ca giu", "14:00", "22:00")

        val off = data(
            api.post("/api/v1/shift-templates/$id/active", manager.accessToken, mapOf("active" to false, "version" to t["version"].asLong()))
                .andExpect(status().isOk),
        )
        assertEquals(false, off["active"].asBoolean())
        // Gửi lại cùng trạng thái: không đổi version, không thêm audit.
        val again = data(api.post("/api/v1/shift-templates/$id/active", manager.accessToken, mapOf("active" to false, "version" to off["version"].asLong())).andExpect(status().isOk))
        assertEquals(off["version"].asLong(), again["version"].asLong())
        assertEquals(1, api.auditRows("SHIFT_TEMPLATE_DEACTIVATED").size)

        assertEquals(1, data(api.get("/api/v1/shift-templates", manager.accessToken).andExpect(status().isOk)).size())
        assertEquals(2, data(api.get("/api/v1/shift-templates?includeInactive=true", manager.accessToken).andExpect(status().isOk)).size())

        data(api.post("/api/v1/shift-templates/$id/active", manager.accessToken, mapOf("active" to true, "version" to again["version"].asLong())).andExpect(status().isOk))
        assertEquals(1, api.auditRows("SHIFT_TEMPLATE_ACTIVATED").size)
    }

    @Test
    fun `only ADMIN and MANAGER can manage templates`() {
        listOf(staff, kitchen, cashier).forEach {
            api.get("/api/v1/shift-templates", it.accessToken).isError(403, "PERMISSION_DENIED")
            api.post("/api/v1/shift-templates", it.accessToken, body("Ca")).isError(403, "PERMISSION_DENIED")
        }
        api.get("/api/v1/shift-templates", null).isError(401, "UNAUTHENTICATED")
        assertTrue(api.auditRows("SHIFT_TEMPLATE_CREATED").isEmpty())
        api.get("/api/v1/shift-templates", admin.accessToken).andExpect(status().isOk)
    }
}
