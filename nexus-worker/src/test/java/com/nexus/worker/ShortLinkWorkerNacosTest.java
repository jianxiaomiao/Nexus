package com.nexus.worker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ShortLinkWorkerNacosTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void demoShortLinkRedirectsAndCustomShortLinkCanBeRegistered() throws Exception {
        mockMvc.perform(get("/s/demo"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://github.com/jianxiaomiao/Nexus"))
                .andExpect(header().string("X-Served-By", "nexus-worker:18082"));

        mockMvc.perform(post("/worker/short-links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"lab4\",\"targetUrl\":\"https://spring.io/projects/spring-cloud\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("lab4"));

        mockMvc.perform(get("/s/lab4"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://spring.io/projects/spring-cloud"));
    }
}
