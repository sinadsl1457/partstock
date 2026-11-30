package com.partstock.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.partstock.catalog.ProductVotes.Other;
import com.partstock.catalog.ProductVotes.Own;
import com.partstock.catalog.ProductVotes.Unknown;
import com.partstock.catalog.ProductVotes.Vote;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductVotesTest {

	@Test
	void 세_번_이상_수집에서_대부분_이_칩셋이면_이_칩셋의_제품() {
		var votes = ProductVotes.of(List.of(new Vote("E1", "rtx-5070-ti", "rtx-5070-ti/pny", 9, 3)));
		assertThat(votes.judge("E1", "rtx-5070-ti")).isEqualTo(new Own("rtx-5070-ti/pny"));
	}

	@Test
	void 수집_횟수가_적으면_아직_모른다() {
		var votes = ProductVotes.of(List.of(new Vote("E1", "rtx-5070-ti", "rtx-5070-ti/pny", 9, 2)));
		assertThat(votes.judge("E1", "rtx-5070-ti")).isEqualTo(new Unknown());
	}

	@Test
	void 처음_보는_번호와_번호_없는_글은_모른다() {
		var votes = ProductVotes.of(List.of());
		assertThat(votes.judge("E9", "rtx-5060")).isEqualTo(new Unknown());
		assertThat(votes.judge(null, "rtx-5060")).isEqualTo(new Unknown());
	}

	@Test
	void 제목_규칙이_고른_종목_중_가장_많은_것으로() {
		var votes = ProductVotes.of(List.of(
				new Vote("E1", "rtx-5070-ti", "rtx-5070-ti/msi/gaming-trio", 7, 4),
				new Vote("E1", "rtx-5070-ti", "rtx-5070-ti/msi", 2, 3),
				new Vote("E1", "rtx-5070-ti", "", 1, 1)));
		assertThat(votes.judge("E1", "rtx-5070-ti")).isEqualTo(new Own("rtx-5070-ti/msi/gaming-trio"));
	}

	/** 5060 검색에 섞여 나오는 5060 Ti 카드 번호: 5060 Ti 검색에서 주인이 정해졌으면 5060에서는 버린다 */
	@Test
	void 다른_칩셋의_제품으로_정해진_번호는_버린다() {
		var votes = ProductVotes.of(List.of(
				new Vote("E2", "rtx-5060-ti-16gb", "rtx-5060-ti-16gb/asus", 5, 3),
				new Vote("E2", "rtx-5060", "", 5, 3)));
		assertThat(votes.judge("E2", "rtx-5060")).isEqualTo(new Other());
		assertThat(votes.judge("E2", "rtx-5060-ti-16gb")).isEqualTo(new Own("rtx-5060-ti-16gb/asus"));
	}

	/** 백플레이트·노트북처럼 제목 규칙이 계속 버리는 번호 */
	@Test
	void 제목_규칙이_거의_늘_버린_번호는_이_칩셋이_아니다() {
		var votes = ProductVotes.of(List.of(new Vote("E3", "rtx-5060", "", 20, 5), new Vote("E3", "rtx-5060", "rtx-5060", 1, 1)));
		assertThat(votes.judge("E3", "rtx-5060")).isEqualTo(new Other());
	}

	@Test
	void 반반이면_모른다() {
		var votes = ProductVotes.of(List.of(new Vote("E4", "rtx-5060", "", 5, 3), new Vote("E4", "rtx-5060", "rtx-5060", 5, 3)));
		assertThat(votes.judge("E4", "rtx-5060")).isEqualTo(new Unknown());
	}
}
