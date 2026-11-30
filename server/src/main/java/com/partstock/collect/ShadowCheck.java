package com.partstock.collect;

import com.partstock.catalog.ListingClassifier.Classification;
import com.partstock.catalog.ProductVotes;
import com.partstock.catalog.ProductVotes.Other;
import com.partstock.catalog.ProductVotes.Own;
import com.partstock.collect.ListingSource.Listing;
import com.partstock.price.PriceStats;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 칩셋 하나의 그림자 계산(docs/design-epid.md 1단계). 수집이 글마다 add로 넘기면, 상품 번호 투표를 모으고
 * 제목 규칙(지금) / 번호 규칙 A(번호 우선 + 번호 없으면 제목) / B(번호만)로 낸 대표가를 비교한다. 화면 시세는 바꾸지 않는다.
 */
final class ShadowCheck {

	private final String chipsetKey;
	private final ProductVotes votes;
	private final Map<ProductVoteStore.Key, Integer> newVotes = new HashMap<>();
	private final List<Long> titlePrices = new ArrayList<>();
	private final List<Long> aPrices = new ArrayList<>();
	private final List<Long> bPrices = new ArrayList<>();
	private int listings, withEpid, decided, agree, adds, removes;

	ShadowCheck(String chipsetKey, ProductVotes votes) {
		this.chipsetKey = chipsetKey;
		this.votes = votes;
	}

	void add(Listing listing, Optional<Classification> byTitle) {
		boolean titleOk = byTitle.isPresent();
		long price = listing.priceCents();
		listings++;
		if (titleOk) {
			titlePrices.add(price);
		}
		if (listing.epid() != null) {
			withEpid++;
			String titleKey = byTitle.map(c -> c.tickerKeys().getLast()).orElse("");
			newVotes.merge(new ProductVoteStore.Key(listing.epid(), chipsetKey, titleKey), 1, Integer::sum);
		}
		switch (votes.judge(listing.epid(), chipsetKey)) {
			case Own own -> {
				decided++;
				if (titleOk) agree++; else adds++;
				aPrices.add(price);
				bPrices.add(price);
			}
			case Other other -> {
				decided++;
				if (titleOk) removes++; else agree++;
			}
			default -> {
				if (titleOk) aPrices.add(price);
			}
		}
	}

	Map<ProductVoteStore.Key, Integer> newVotes() {
		return newVotes;
	}

	QualityStore.Row row(Instant hour, int minListings) {
		return new QualityStore.Row(hour, chipsetKey, listings, withEpid, decided, agree, adds, removes,
				titlePrices.size(), price(titlePrices, minListings), aPrices.size(), price(aPrices, minListings),
				bPrices.size(), price(bPrices, minListings));
	}

	private static Long price(List<Long> prices, int minListings) {
		return PriceStats.of(prices, minListings).map(PriceStats::priceCents).orElse(null);
	}
}
