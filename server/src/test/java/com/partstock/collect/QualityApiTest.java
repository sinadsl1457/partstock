package com.partstock.collect;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.partstock.TestcontainersConfiguration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "partstock.collect.cron=-")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class QualityApiTest {

	@Autowired MockMvc mvc;
	@Autowired QualityStore store;
	@Autowired JdbcClient jdbc;

	@Test
	void 가장_최근_시각의_칩셋별_숫자와_합계를_준다() throws Exception {
		jdbc.sql("delete from quality_check").update();
		Instant old = Instant.parse("2026-11-30T07:00:00Z");
		Instant now = Instant.parse("2026-11-30T08:00:00Z");
		store.upsert(new QualityStore.Row(old, "rtx-5060", 1, 1, 1, 1, 0, 0, 1, null, 1, null, 1, null));
		store.upsert(new QualityStore.Row(now, "rtx-5060", 55, 30, 20, 18, 1, 1, 50, 47_479L, 49, 48_000L, 20, null));
		store.upsert(new QualityStore.Row(now, "rtx-5070-ti", 60, 40, 30, 30, 0, 0, 55, 137_920L, 55, 137_920L, 30, 138_000L));

		mvc.perform(get("/api/quality"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hour").value("2026-11-30T08:00:00Z"))
				.andExpect(jsonPath("$.total.listings").value(115))
				.andExpect(jsonPath("$.total.epidRemoves").value(1))
				.andExpect(jsonPath("$.chipsets[0].chipsetKey").value("rtx-5060"))
				.andExpect(jsonPath("$.chipsets[0].titlePrice").value(47_479))
				.andExpect(jsonPath("$.chipsets[0].bPrice").doesNotExist());
	}
}
