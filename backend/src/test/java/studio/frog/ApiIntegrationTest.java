package studio.frog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import studio.frog.domain.Role;
import studio.frog.repo.AppUserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    @Test
    void protected_endpoints_require_a_token_and_the_right_role() throws Exception {
        mvc.perform(get("/api/client/dashboard")).andExpect(status().isUnauthorized());
        String client = login("client@demo.frogstudios.in", "frog-demo-2026");
        mvc.perform(get("/api/client/dashboard?days=30").header("Authorization", client))
                .andExpect(status().isOk()).andExpect(jsonPath("$.kpis.length()").value(8));
        mvc.perform(get("/api/admin/users").header("Authorization", client)).andExpect(status().isForbidden());
        mvc.perform(get("/api/analyst/clients").header("Authorization", client)).andExpect(status().isForbidden());
    }

    @Test
    void wrong_password_is_rejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"client@demo.frogstudios.in\",\"password\":\"nope\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void analyst_only_sees_assigned_clients() throws Exception {
        String admin = login("admin@test.frog", "admin-password-123");
        // a second analyst with no clients
        mvc.perform(post("/api/admin/users").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"other@test.frog\",\"name\":\"Other\",\"role\":\"ANALYST\",\"password\":\"other-password-1\"}"))
                .andExpect(status().isCreated());
        String other = login("other@test.frog", "other-password-1");
        Long clientId = users.findByEmailIgnoreCase("client@demo.frogstudios.in").orElseThrow().getId();
        mvc.perform(get("/api/analyst/clients").header("Authorization", other)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/analyst/clients/" + clientId + "/dashboard").header("Authorization", other)).andExpect(status().isForbidden());

        String analyst = login("analyst@demo.frogstudios.in", "frog-demo-2026");
        mvc.perform(get("/api/analyst/clients/" + clientId + "/dashboard").header("Authorization", analyst)).andExpect(status().isOk());
        mvc.perform(post("/api/analyst/clients/" + clientId + "/notes").header("Authorization", analyst).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"INSIGHT\",\"title\":\"t\",\"body\":\"b\"}")).andExpect(status().isCreated());
    }

    @Test
    void brand_dna_public_view_hides_studio_draft_until_unlocked() throws Exception {
        String body = mvc.perform(multipart("/api/brand-dna")
                        .param("companyName", "Acme").param("contactName", "Asha").param("email", "asha@example.com")
                        .param("industry", "Technology & SaaS").param("description", "We build accounting software")
                        .param("values", "Innovation", "Trust").param("energy", "80").param("consent", "on"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode r = json.readTree(body);
        String id = r.get("id").asText();
        org.assertj.core.api.Assertions.assertThat(r.has("full")).isFalse();
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("positioningDraft");

        mvc.perform(post("/api/brand-dna/" + id + "/unlock").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"hi\"}"))
                .andExpect(jsonPath("$.status").value("UNLOCK_REQUESTED"));

        String admin = login("admin@test.frog", "admin-password-123");
        mvc.perform(patch("/api/admin/brand-dna/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"UNLOCKED\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/brand-dna/" + id)).andExpect(jsonPath("$.full.positioningDraft").exists());
    }

    @Test
    void brand_dna_requires_consent_and_valid_email() throws Exception {
        mvc.perform(multipart("/api/brand-dna").param("companyName", "A").param("contactName", "B").param("email", "a@b.co")
                .param("industry", "Other").param("description", "x")).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/brand-dna").param("companyName", "A").param("contactName", "B").param("email", "bad")
                .param("industry", "Other").param("description", "x").param("consent", "on")).andExpect(status().isBadRequest());
    }

    @Test
    void contact_form_is_accepted() throws Exception {
        mvc.perform(post("/api/submit-form").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ravi\",\"email\":\"ravi@example.com\",\"services\":[\"Branding\"],\"brand\":\"Acme\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        org.assertj.core.api.Assertions.assertThat(users.countByRole(Role.ADMIN)).isGreaterThanOrEqualTo(1);
    }
}
