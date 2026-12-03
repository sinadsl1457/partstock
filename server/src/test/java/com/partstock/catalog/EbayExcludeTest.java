package com.partstock.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * eBay 바로가기에서 뺄 단어. eBay는 "Ryzen 5 7600"에 7600X를, "RTX 5070"에 5070 Ti를 같이 찾아 줘서
 * 싼 순으로 열면 다른 모델이 앞을 채웠다(11/25 사용자 발견). 단어 모양은 eBay에서 실제로 빠지는지 확인한 것.
 */
class EbayExcludeTest {

	static ChipsetDef chipset(String key) {
		return ListingClassifierTest.chipset(key);
	}

	@Test
	void 뒤에_붙으면_다른_모델인_이름을_뺀다() {
		assertThat(chipset("ryzen-5-7600").ebayExclude()).containsExactly("7600X");
		assertThat(chipset("ryzen-9-9950x").ebayExclude()).containsExactly("9950X3");
		assertThat(chipset("rtx-5090").ebayExclude()).containsExactly("5090D");
		assertThat(chipset("rtx-5070").ebayExclude()).containsExactly("SUPER", "5070SUPER", "TI", "5070TI");
		assertThat(chipset("rx-7600").ebayExclude()).containsExactly("XT", "7600XT");
		// 번호가 두 토큰이면 띄어 쓴 쪽만
		assertThat(chipset("rtx-4070-ti").ebayExclude()).containsExactly("SUPER");
		// 4070 Super는 뒤가 아니라 가운데에 Ti가 끼는 4070 Ti Super가 같이 나와서(11/30) 따로 뺀다
		assertThat(chipset("rtx-4070-super").ebayExclude()).containsExactly("TI");
	}

	@Test
	void 다른_모델이_없는_종목은_그대로() {
		assertThat(chipset("ryzen-5-7600x").ebayExclude()).containsExactly("7600X3");
		assertThat(chipset("rtx-5070-ti").ebayExclude()).containsExactly("SUPER");
		assertThat(chipset("ddr5-2x16gb").ebayExclude()).isEmpty();
		assertThat(chipset("990-pro-2tb").ebayExclude()).isEmpty();
	}

	/** 램 1개짜리 링크는 다른 용량·묶음 글을 뺀다(12/3: DDR5 32GB 링크 위쪽이 2×16GB 묶음과 8GB 글) */
	@Test
	void 램_1개짜리_링크는_다른_용량과_묶음을_뺀다() {
		assertThat(chipset("ddr5-32gb").ebayExclude())
				.containsExactly("4GB", "8GB", "16GB", "24GB", "48GB", "64GB", "96GB", "128GB", "2x16GB", "2x16", "KIT");
	}

	/**
	 * 링크에서 빼는 단어가 붙은 제목은 시세에서도 버려야 한다. 아니면 우리가 센 글을 링크가 숨겨서
	 * 링크 맨 위 가격이 앱 시세보다 비싸 보인다. 종목 이름만 있는 제목은 세고, 거기에 빼는 단어를 붙이면 버리는지 본다.
	 */
	@Test
	void 링크에서_빼는_단어가_붙은_글은_시세에서도_버린다() {
		for (Category category : Category.values()) {
			for (ChipsetDef c : Catalog.chipsets(category)) {
				String base = c.category() == Category.RAM ? c.ebayQuery() : c.displayName();
				assertThat(ListingClassifier.classify(c, base)).as(base).isPresent();
				// 다른 모델 단어(7600X·5070TI)는 이름에 붙어 쓰여서 위 테스트로 따로 본다. 램 용량·묶음 단어만 여기서
				var words = new java.util.ArrayList<>(Catalog.linkExcludes(category));
				if (category == Category.RAM) {
					words.addAll(c.ebayExclude());
				}
				for (String w : words) {
					assertThat(ListingClassifier.classify(c, base + " " + w)).as(base + " + " + w).isEmpty();
				}
			}
		}
	}

	/** SSD 링크는 모델 이름을 따옴표로 묶는다. 안 묶으면 "990 PRO"에 더 싼 일반 990이 섞여 맨 위를 채웠다(12/3) */
	@Test
	void SSD_링크는_모델_이름을_묶는다() {
		assertThat(chipset("990-pro-1tb").linkQuery()).isEqualTo("Samsung \"990 PRO\" 1TB");
		assertThat(chipset("990-evo-plus-2tb").linkQuery()).isEqualTo("Samsung \"990 EVO Plus\" 2TB");
		assertThat(chipset("sn850x-1tb").linkQuery()).isEqualTo("WD Black \"SN850X\" 1TB");
		assertThat(chipset("p3-plus-1tb").linkQuery()).isEqualTo("Crucial \"P3 Plus\" 1TB");
		assertThat(chipset("p41-1tb").linkQuery()).isEqualTo("SK hynix Platinum \"P41\" 1TB");
		// 모든 SSD가 묶여야 한다(모델 이름과 modelTokens가 어긋나면 그대로 남는다)
		Catalog.chipsets(Category.SSD).forEach(c -> assertThat(c.linkQuery()).as(c.key()).contains("\""));
		// 다른 분류는 링크 검색어 = 수집 검색어
		assertThat(chipset("rtx-5070-ti").linkQuery()).isEqualTo(chipset("rtx-5070-ti").ebayQuery());
	}

	/** 전체 목록을 눈으로 보려고 남긴다: ./gradlew test --tests '*EbayExcludeTest' -i */
	@Test
	void 전체_목록() {
		Arrays.stream(Category.values()).flatMap(c -> Catalog.chipsets(c).stream())
				.filter(c -> !c.ebayExclude().isEmpty())
				.forEach(c -> System.out.printf("%-22s %s -%s%n", c.key(), c.displayName(), String.join(" -", c.ebayExclude())));
	}
}
