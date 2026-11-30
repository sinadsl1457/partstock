package com.partstock.collect;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/quality  상품 번호 그림자 수집(docs/design-epid.md 1단계)의 가장 최근 시각 숫자.
 * 개수·대표가(센트)뿐이라 공개해도 된다. 앱·웹은 쓰지 않고, 2단계 판정 때 사람이 본다.
 */
@RestController
public class QualityController {

	public record Summary(int listings, int withEpid, int epidDecided, int epidAgree, int epidAdds, int epidRemoves) {}

	public record Response(String hour, Summary total, List<QualityStore.Row> chipsets) {}

	private final QualityStore store;

	public QualityController(QualityStore store) {
		this.store = store;
	}

	@GetMapping("/api/quality")
	public Response latest() {
		List<QualityStore.Row> rows = store.latest();
		Summary total = new Summary(
				rows.stream().mapToInt(QualityStore.Row::listings).sum(),
				rows.stream().mapToInt(QualityStore.Row::withEpid).sum(),
				rows.stream().mapToInt(QualityStore.Row::epidDecided).sum(),
				rows.stream().mapToInt(QualityStore.Row::epidAgree).sum(),
				rows.stream().mapToInt(QualityStore.Row::epidAdds).sum(),
				rows.stream().mapToInt(QualityStore.Row::epidRemoves).sum());
		return new Response(rows.isEmpty() ? null : rows.getFirst().hour().toString(), total, rows);
	}
}
