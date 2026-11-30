package com.partstock.catalog;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * eBay 상품 번호(ePID) → 우리 종목. 수집 때 쌓은 투표(product_vote)로 정한다(설계: docs/design-epid.md).
 * 칩셋 X 검색에서 번호 E가 붙은 글을 볼 때마다, 제목 규칙이 고른 종목(못 고르면 "")에 글 수를 더한다.
 * 여러 수집에 걸쳐 쌓인 표로 "E는 X의 제품인가"를 판단한다. 순수 Java(수집·점검·테스트가 같이 쓴다).
 */
public final class ProductVotes {

	/** 이만큼의 수집에서 본 뒤에만 판단한다. 처음 몇 글이 틀린 번호를 굳히지 않게 */
	static final int MIN_RUNS = 3;
	/** 제목 규칙이 이 비율 이상 X라고 하면 X의 제품 */
	static final double OWN_RATIO = 0.8;
	/** 이 비율 미만이면 X의 제품이 아니다(5060 검색에 섞인 5060 Ti·노트북 번호) */
	static final double OTHER_RATIO = 0.2;

	/** tickerKey: 제목 규칙이 고른 가장 깊은 종목. 제목 규칙이 버렸으면 "" */
	public record Vote(String epid, String chipsetKey, String tickerKey, int listings, int runs) {}

	public sealed interface Verdict {}

	/** 이 칩셋의 제품. 제목과 상관없이 tickerKey 종목에 센다 */
	public record Own(String tickerKey) implements Verdict {}

	/** 다른 칩셋의 제품이거나 이 칩셋이 아니다. 버린다 */
	public record Other() implements Verdict {}

	/** 아직 모름(표가 적거나 애매함). 제목 규칙으로 판단한다 */
	public record Unknown() implements Verdict {}

	private final Map<String, Map<String, List<Vote>>> byEpid;

	private ProductVotes(Map<String, Map<String, List<Vote>>> byEpid) {
		this.byEpid = byEpid;
	}

	public static ProductVotes of(Collection<Vote> votes) {
		Map<String, Map<String, List<Vote>>> m = new HashMap<>();
		for (Vote v : votes) {
			m.computeIfAbsent(v.epid(), e -> new HashMap<>()).computeIfAbsent(v.chipsetKey(), c -> new java.util.ArrayList<>()).add(v);
		}
		return new ProductVotes(m);
	}

	public Verdict judge(String epid, String chipsetKey) {
		if (epid == null) {
			return new Unknown();
		}
		Map<String, List<Vote>> chipsets = byEpid.getOrDefault(epid, Map.of());
		String own = owner(chipsets.getOrDefault(chipsetKey, List.of()));
		if (own != null) {
			return new Own(own);
		}
		// 다른 칩셋이 이 번호의 주인으로 정해졌으면 여기서는 버린다
		for (var e : chipsets.entrySet()) {
			if (!e.getKey().equals(chipsetKey) && owner(e.getValue()) != null) {
				return new Other();
			}
		}
		List<Vote> here = chipsets.getOrDefault(chipsetKey, List.of());
		if (runs(here) >= MIN_RUNS && ratio(here) < OTHER_RATIO) {
			return new Other();
		}
		return new Unknown();
	}

	/** 이 칩셋의 표로 주인이 정해지면 종목 키, 아니면 null. 종목은 제목 규칙이 가장 많이 고른 것 */
	private static String owner(List<Vote> votes) {
		if (runs(votes) < MIN_RUNS || ratio(votes) < OWN_RATIO) {
			return null;
		}
		Map<String, Integer> byTicker = votes.stream().filter(v -> !v.tickerKey().isEmpty())
				.collect(Collectors.toMap(Vote::tickerKey, Vote::listings, Integer::sum));
		return byTicker.entrySet().stream()
				.max(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
						.thenComparing(Map.Entry::getKey, Comparator.reverseOrder()))
				.map(Map.Entry::getKey)
				.orElse(null);
	}

	private static int runs(List<Vote> votes) {
		return votes.stream().mapToInt(Vote::runs).max().orElse(0);
	}

	private static double ratio(List<Vote> votes) {
		int total = votes.stream().mapToInt(Vote::listings).sum();
		int ok = votes.stream().filter(v -> !v.tickerKey().isEmpty()).mapToInt(Vote::listings).sum();
		return total == 0 ? 0 : (double) ok / total;
	}
}
