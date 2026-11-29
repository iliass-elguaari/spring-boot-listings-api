package com.example.listings;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

// Starts the whole app (on H2) and checks the generated API docs describe the real endpoints.
@SpringBootTest
@AutoConfigureMockMvc
class ApiDocsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void openApiJsonListsTheListingEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Listings API"))
                .andExpect(jsonPath("$.paths['/listings'].get").exists())
                .andExpect(jsonPath("$.paths['/listings'].post").exists())
                .andExpect(jsonPath("$.paths['/listings/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/listings/{id}'].delete").exists());
    }

    @Test
    void swaggerUiPageIsServed() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }
}
