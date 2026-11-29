# eBay Marketplace Insights API 신청 초안

> **11/29 결론: 신청할 수 없다.** EPN 신청 양식(developer-questionnaire)에서 "Marketplace Insights를 요청하느냐"에 Yes를 누르면 "지금은 이 데이터 접근을 줄 수 없다. 네트워크 전체 제한이라 예외가 없다"가 뜬다. 아래 초안은 기록으로만 둔다. EPN 가입과 캠페인 ID는 그대로 있어서, 제휴 추적은 따로 정하면 넣을 수 있다.

팔린 가격(최근 90일)을 받으려고 신청하는 글의 초안. 제출은 사용자가 직접 한다.

## 신청 순서 (eBay "Buy APIs Requirements" 페이지 기준, 11/29 확인)

1. eBay Partner Network(EPN) 계정을 만든다. eBay 계정으로 로그인한다.
2. EPN에 로그인한 채로 Buy API Application 양식을 연다: https://partnernetwork.ebay.com/page/developer-questionnaire 아래 영어 글을 쓴다.
3. 확인 메일이 오면 답장으로 화면 캡처(mocks)와 데이터 흐름을 보낸다. 첨부할 것:
   - `docs/images/web.png`, `docs/images/app-board.png`, `docs/images/app-ticker.png`
   - 아래 "Data flow" 절
4. EPN이 10영업일 안에 답한다.
5. 승인되면 개발자 계정으로 로그인해 Application Growth Check 티켓을 연다: https://developer.ebay.com/my/support/tickets?tab=app-check
   - 제목: `Buy API Production Access (<eBay 사용자 ID>)`
   - 내용: EPN 사용자 ID, 샌드박스 시험 방법, EPN 승인 메일
6. 검토, 요청 사항 수정, 계약 서명을 거친 뒤 사용이 열린다. 승인 보장은 없다.

- eBay 직원 답변(커뮤니티): 5번 티켓이 곧 Application Growth Check 양식이다. 양식에서는 eBay에 어떤 사업이 생기는지를 설명해야 한다.
- 커뮤니티 답변: "가격 비교만 하려는 신청은 승인하지 않는다". 그래서 신청 글은 eBay로 구매자를 보내는 점을 앞에 세우고, 다른 판매처와 비교한 이야기는 뺐다.

확인하지 못한 것:
- Marketplace Insights 문서 자체는 로그인해야 보인다.
- API License Agreement의 데이터 보관 조항은 아직 읽지 않았다.

## 신청 글 (영어, 붙여 넣기용)

**Application name:** PartStock

**Website / app:**
- Web: https://partstock-two.vercel.app/en
- Android: https://play.google.com/store/apps/details?id=com.taektoy.partstock
- Privacy policy: https://partstock-two.vercel.app/en/privacy

**What the application does**

PartStock is a free, non-commercial price tracker for PC components: graphics cards, RAM, CPUs and SSDs (101 product groups). It shows each product group like a stock ticker. Users see the current market price, the 24-hour change, and charts from 1 day to all-time. It runs on the web and on Android.

All price data comes from eBay. Today we use the Browse API (EBAY_US, new condition, Buy It Now only), about 3,300 calls per day. Every price is labelled "Source: eBay". Every product page has a button that opens the matching eBay search, filtered to US, new, Buy It Now, lowest price first. So the app's purpose is to send buyers to eBay listings.

**Why we need Marketplace Insights**

Our users are PC builders deciding when to buy a part. Today we show asking prices from active listings (Browse API). Asking prices include listings that never sell, so the number we show is often higher than what buyers actually pay on eBay. That makes eBay look more expensive than it is, and users leave to shop elsewhere.

With sold-item prices, we can show "what this part actually sells for on eBay" next to current listings. Users can see that a listing is a good deal and click through to buy it on eBay. Every outbound link carries EPN tracking, so the feature directly drives purchases on eBay.

**Planned usage**

- One `item_sales/search` call per product group per day, using the same keyword and category filters we use for the Browse API.
- Up to 5 pages each, so at most about 500 calls per day.
- Marketplace: EBAY_US only. Condition: new only.

**Data handling**

- We store only aggregate numbers per product group per day: median sold price, lower-quartile sold price, number of sales.
- We do not store item IDs, titles, images, seller names or buyer data.
- Raw responses are used in memory to compute these numbers and then discarded.
- Users do not sign up. We collect no personal data beyond an anonymous push-notification token for price alerts.

**Display**

- Sold-price statistics are shown as a separate "eBay sold price" line next to the existing asking-price line.
- It is labelled with eBay as the source and links back to eBay.
- We do not show individual sold listings.

**Affiliate tracking:** We will add eBay Partner Network tracking to all outbound eBay links (web and app). We will show an affiliate disclosure and update our privacy policy to match.

**Data flow**

```
eBay Browse API (hourly) ─┐
                          ├─> PartStock server (AWS) ──> aggregate per product group
eBay Marketplace Insights ┘     raw listings discarded      (median, quartiles, count)
(daily)                                                       │
                                                              ▼
                                      PostgreSQL: daily numbers only
                                                              │
                                                              ▼
                                   Web (Next.js) / Android app: charts + "Source: eBay"
                                                              │
                                                              ▼
                                       "View on eBay" button → eBay search results
```

## 승인 뒤 할 일 (EPN 제휴 추적을 넣기로 함, 11/29 사용자 결정)

- 서버가 만드는 eBay 링크에 EPN 추적 값을 붙인다(캠페인 ID `5339265227`, 11/29 가입). 웹·앱은 서버 링크를 그대로 쓴다.
- 웹·앱에 "eBay 링크는 제휴 링크" 고지를 넣는다.
- 개인정보 처리방침(`/ko/privacy`, `/en/privacy`)을 같이 고친다.
- Play Console의 광고·데이터 보안 항목을 다시 확인한다.
