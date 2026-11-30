package com.partstock.collect;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** quality_check 표: 칩셋별 매시간 제목 규칙 vs 상품 번호 규칙 비교 숫자. 수집이 쓰고 /api/quality가 읽는다. */
@Repository
public class QualityStore {

	/** 가격은 시세가 없으면(글 부족) null */
	public record Row(Instant hour, String chipsetKey, int listings, int withEpid, int epidDecided, int epidAgree,
			int epidAdds, int epidRemoves, int titleCount, Long titlePrice, int aCount, Long aPrice, int bCount, Long bPrice) {}

	private final JdbcClient jdbc;

	public QualityStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void upsert(Row r) {
		jdbc.sql("""
				insert into quality_check (hour, chipset_key, listings, with_epid, epid_decided, epid_agree, epid_adds,
				    epid_removes, title_count, title_price, a_count, a_price, b_count, b_price)
				values (:hour, :chipset, :listings, :withEpid, :decided, :agree, :adds, :removes, :tc, :tp, :ac, :ap, :bc, :bp)
				on conflict (hour, chipset_key) do update set listings = excluded.listings, with_epid = excluded.with_epid,
				    epid_decided = excluded.epid_decided, epid_agree = excluded.epid_agree, epid_adds = excluded.epid_adds,
				    epid_removes = excluded.epid_removes, title_count = excluded.title_count, title_price = excluded.title_price,
				    a_count = excluded.a_count, a_price = excluded.a_price, b_count = excluded.b_count, b_price = excluded.b_price
				""")
				.param("hour", r.hour().atOffset(ZoneOffset.UTC))
				.param("chipset", r.chipsetKey())
				.param("listings", r.listings())
				.param("withEpid", r.withEpid())
				.param("decided", r.epidDecided())
				.param("agree", r.epidAgree())
				.param("adds", r.epidAdds())
				.param("removes", r.epidRemoves())
				.param("tc", r.titleCount())
				.param("tp", r.titlePrice())
				.param("ac", r.aCount())
				.param("ap", r.aPrice())
				.param("bc", r.bCount())
				.param("bp", r.bPrice())
				.update();
	}

	/** 가장 최근 시각의 칩셋별 숫자 */
	public List<Row> latest() {
		return jdbc.sql("""
				select hour, chipset_key, listings, with_epid, epid_decided, epid_agree, epid_adds, epid_removes,
				    title_count, title_price, a_count, a_price, b_count, b_price
				from quality_check where hour = (select max(hour) from quality_check) order by chipset_key
				""")
				.query((rs, i) -> new Row(rs.getTimestamp(1).toInstant(), rs.getString(2), rs.getInt(3), rs.getInt(4),
						rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getInt(9), (Long) rs.getObject(10),
						rs.getInt(11), (Long) rs.getObject(12), rs.getInt(13), (Long) rs.getObject(14)))
				.list();
	}
}
