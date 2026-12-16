package com.devconnect.DevConnect;

import com.devconnect.DevConnect.model.Skill;
import com.devconnect.DevConnect.repository.ProjectMemberRepository;
import com.devconnect.DevConnect.repository.ProjectRepository;
import com.devconnect.DevConnect.repository.DeveloperRepository;
import com.devconnect.DevConnect.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class DevConnectApiIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DeveloperRepository developerRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private SkillRepository skillRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Long javaSkillId;
    private Long springSkillId;
    private Long reactSkillId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        developerRepository.deleteAll();

        javaSkillId = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.save(new Skill("Java", "Backend"))).getId();
        springSkillId = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.save(new Skill("Spring Boot", "Backend"))).getId();
        reactSkillId = skillRepository.findByNameIgnoreCase("React")
                .orElseGet(() -> skillRepository.save(new Skill("React", "Frontend"))).getId();
    }

    @Test
    void developerModuleLifecycleAndEdgeCases() throws Exception {
        String createPayload = """
                {
                  "name": "Alice Johnson",
                  "email": "alice@example.com",
                  "phoneNumber": "+919876543210",
                  "bio": "Backend engineer working with Java and Spring",
                  "githubUrl": "https://github.com/alice",
                  "linkedInUrl": "https://linkedin.com/in/alice",
                  "yearsOfExperience": 4.5,
                  "skillIds": [%d, %d]
                }
                """.formatted(javaSkillId, springSkillId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Alice Johnson"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.yearsOfExperience").value(4.5))
                .andExpect(jsonPath("$.skills", containsInAnyOrder("Java", "Spring Boot")))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.projectsOwned").doesNotExist())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long aliceId = createdJson.get("id").asLong();
        String originalCreatedAt = createdJson.get("createdAt").asString();

        // Duplicate email -> 409 Conflict
        mockMvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alice Clone",
                                  "email": "alice@example.com",
                                  "phoneNumber": "+919876543211",
                                  "bio": "Duplicate email check",
                                  "yearsOfExperience": 2.0
                                }
                                """))
                .andExpect(status().isConflict());

        // Retrieve by ID & unknown ID
        mockMvc.perform(get("/api/v1/developers/{id}", aliceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Johnson"));

        mockMvc.perform(get("/api/v1/developers/{id}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // List all
        mockMvc.perform(get("/api/v1/developers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Skill search (matching case-insensitive & nonmatching)
        mockMvc.perform(get("/api/v1/developers/search").param("skill", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(aliceId));

        mockMvc.perform(get("/api/v1/developers/search").param("skill", "Rust"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Full update (PUT) — clears optional githubUrl/linkedInUrl and replaces skills
        MvcResult putResult = mockMvc.perform(put("/api/v1/developers/{id}", aliceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alice Updated",
                                  "email": "alice.updated@example.com",
                                  "phoneNumber": "+919876543219",
                                  "bio": "Fullstack engineer",
                                  "yearsOfExperience": 5.0,
                                  "skillIds": [%d]
                                }
                                """.formatted(reactSkillId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.githubUrl").value(nullValue()))
                .andExpect(jsonPath("$.skills", contains("React")))
                .andReturn();

        String updatedCreatedAt = objectMapper.readTree(putResult.getResponse().getContentAsString())
                .get("createdAt").asString();
        assertEquals(
                LocalDateTime.parse(originalCreatedAt).truncatedTo(ChronoUnit.MILLIS),
                LocalDateTime.parse(updatedCreatedAt).truncatedTo(ChronoUnit.MILLIS)
        );

        // Partial update (PATCH) — omitted & explicit null fields remain unchanged
        mockMvc.perform(patch("/api/v1/developers/{id}", aliceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bio": "Senior Fullstack Engineer",
                                  "email": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice.updated@example.com"))
                .andExpect(jsonPath("$.bio").value("Senior Fullstack Engineer"))
                .andExpect(jsonPath("$.yearsOfExperience").value(5.0))
                .andExpect(jsonPath("$.skills", contains("React")));
    }

    @Test
    void projectModuleLifecycleAndRelationships() throws Exception {
        long ownerId = createDeveloper("Owner Dev", "owner@example.com", "+919800000001", List.of(javaSkillId));
        long contributorId = createDeveloper("Contrib Dev", "contrib@example.com", "+919800000002", List.of(reactSkillId));

        // Create project
        String createProjectPayload = """
                {
                  "projectTitle": "DevConnect Hub",
                  "description": "Developer collaboration platform",
                  "ownerId": %d,
                  "githubUrl": "https://github.com/devconnect/hub",
                  "techStackIds": [%d, %d],
                  "members": [
                    { "developerId": %d, "role": "OWNER" },
                    { "developerId": %d, "role": "CONTRIBUTOR" }
                  ]
                }
                """.formatted(ownerId, javaSkillId, springSkillId, ownerId, contributorId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProjectPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.projectTitle").value("DevConnect Hub"))
                .andExpect(jsonPath("$.owner.id").value(ownerId))
                .andExpect(jsonPath("$.owner.name").value("Owner Dev"))
                .andExpect(jsonPath("$.owner.projectsOwned").doesNotExist())
                .andExpect(jsonPath("$.techStack", containsInAnyOrder("Java", "Spring Boot")))
                .andExpect(jsonPath("$.members", hasSize(2)))
                .andReturn();

        long projectId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate project title for same owner -> 409 Conflict
        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProjectPayload))
                .andExpect(status().isConflict());

        // Get by ID, list all, unknown ID
        mockMvc.perform(get("/api/v1/projects/{id}", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectTitle").value("DevConnect Hub"));

        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/v1/projects/{id}", 99999L))
                .andExpect(status().isNotFound());

        // Projects by developer ID (works for both owner and contributor, no duplicates)
        mockMvc.perform(get("/api/v1/projects/developers/{id}", ownerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(projectId));

        mockMvc.perform(get("/api/v1/projects/developers/{id}", contributorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(projectId));

        mockMvc.perform(get("/api/v1/projects/developers/{id}", 99999L))
                .andExpect(status().isNotFound());

        // Skill search matching & nonmatching
        mockMvc.perform(get("/api/v1/projects/search").param("skill", "spring boot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/v1/projects/search").param("skill", "Go"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // PUT full update — change role for existing member and swap techStack
        mockMvc.perform(put("/api/v1/projects/{id}", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectTitle": "DevConnect Platform v2",
                                  "description": "Updated architecture",
                                  "ownerId": %d,
                                  "techStackIds": [%d],
                                  "members": [
                                    { "developerId": %d, "role": "ADMIN" }
                                  ]
                                }
                                """.formatted(ownerId, reactSkillId, contributorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectTitle").value("DevConnect Platform v2"))
                .andExpect(jsonPath("$.githubUrl").value(nullValue()))
                .andExpect(jsonPath("$.techStack", contains("React")))
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].role").value("ADMIN"));

        // PATCH partial update — untouched fields remain unchanged
        mockMvc.perform(patch("/api/v1/projects/{id}", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Patched description only",
                                  "projectTitle": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectTitle").value("DevConnect Platform v2"))
                .andExpect(jsonPath("$.description").value("Patched description only"))
                .andExpect(jsonPath("$.techStack", contains("React")))
                .andExpect(jsonPath("$.members", hasSize(1)));

        // Owner's activeProjectCount reflects persisted owned project
        mockMvc.perform(get("/api/v1/developers/{id}", ownerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProjectCount").value(1));

        // Unknown skillId / unknown ownerId / invalid blank PATCH -> expected 4xx
        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectTitle": "Invalid Owner Project",
                                  "description": "Should fail with 404",
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/projects/{id}", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectTitle": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    private long createDeveloper(String name, String email, String phone, List<Long> skillIds) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "email": "%s",
                  "phoneNumber": "%s",
                  "bio": "Software Developer",
                  "yearsOfExperience": 3.0,
                  "skillIds": %s
                }
                """.formatted(name, email, phone, skillIds.toString());

        MvcResult res = mockMvc.perform(post("/api/v1/developers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
