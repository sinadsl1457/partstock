package com.partstock.collect;

import com.partstock.catalog.ProductVotes.Vote;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** product_vote 표: 상품 번호 투표. 수집(CollectService)이 시작할 때 읽고, 칩셋마다 더한다. */
@Repository
public class ProductVoteStore {

	/** 투표 한 칸의 열쇠(번호, 칩셋, 제목 규칙이 고른 종목) */
	public record Key(String epid, String chipsetKey, String tickerKey) {}

	private final JdbcClient jdbc;

	public ProductVoteStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Vote> all() {
		return jdbc.sql("select epid, chipset_key, ticker_key, listings, runs from product_vote")
				.query((rs, i) -> new Vote(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getInt(5)))
				.list();
	}

	/** 이번 수집에서 본 글 수를 더하고, 수집 횟수를 1 올린다 */
	public void add(Map<Key, Integer> listingsByKey, Instant at) {
		listingsByKey.forEach((k, n) -> jdbc.sql("""
				insert into product_vote (epid, chipset_key, ticker_key, listings, runs, last_seen)
				values (:epid, :chipset, :ticker, :n, 1, :at)
				on conflict (epid, chipset_key, ticker_key) do update
				set listings = product_vote.listings + excluded.listings, runs = product_vote.runs + 1, last_seen = excluded.last_seen
				""")
				.param("epid", k.epid())
				.param("chipset", k.chipsetKey())
				.param("ticker", k.tickerKey())
				.param("n", n)
				.param("at", at.atOffset(ZoneOffset.UTC))
				.update());
	}
}
