# eBay Application Growth Check 양식 답변 (11/29)

양식: https://developer.ebay.com/my/support/tickets?tab=app-check
양식 맨 아래에 "Order·Offer·**Marketplace Insights API는 요청으로 열어 주지 않는다**"고 적혀 있다. 그래서 이 양식으로는 **Browse API 호출 한도 늘리기**를 신청한다. Insights는 EPN 쪽 Buy API Application(`ebay-insights-application.md`)에서만 기대할 수 있다.

`<...>` 칸은 직접 채운다.

---

## General Details

**What are you requesting access to?**
```
API Rate Limit Increase (Browse API)
```

**Email address of the eBay account used for eBay Partner Network**
```
<EPN에 가입한 eBay 계정 이메일>
```

**App ID / Client ID of your production keyset**
```
<개발자 포털 > Application Keys > Production의 App ID(Client ID)>
```
Cert ID(Client Secret)는 절대 넣지 않는다.

## Business Details

**High-level overview of your business**
```
PartStock is a free price tracker for PC components: graphics cards, RAM, CPUs and SSDs (101 product groups). It shows each product group like a stock ticker: current eBay market price, 24-hour change, and charts from 1 day to all-time. It is available on the web and on Android (Google Play), in English and Korean. All prices come from eBay listings and are labelled "Source: eBay". Every product page has a "View on eBay" button that opens the matching eBay search (US, new, Buy It Now, lowest price first), so users go to eBay to buy.
```

**Primary Business Model**
```
Price Comparison / Content. PartStock is a price-tracking site and app for PC parts that sends buyers to eBay listings through eBay Partner Network links.
```

**Which countries are you planning to drive business in with eBay?**
```
United States (EBAY_US). We track eBay.com listings that ship within the US. The site and app are in English and Korean; users buy from eBay.com US listings.
```

**Website URLs for all sites where you plan to promote eBay**
```
https://partstock-two.vercel.app
https://play.google.com/store/apps/details?id=com.taektoy.partstock (Android app)
```

**Overview of how eBay items are or will be shared with your users** (캡처 첨부: `docs/images/web.png`, `docs/images/app-ticker.png`)
```
We do not show individual listings. For each product group (for example "RTX 5070 Ti" or "DDR5 32GB"), we show a market price computed from current eBay listings, plus the number of listings and a price chart. Next to the price is a "View on eBay" button. It opens eBay search results for the same product with the same filters we used (US, new, Buy It Now, sorted by lowest price). This lets users check the price on eBay and buy there. We are adding eBay Partner Network tracking (campaign 5339265227) to all of these links. Screenshots attached.
```

**Estimated additional eBay sales volume** (직접 고쳐도 된다. 아직 방문·설치 수가 적어 추정이다)
```
We are early stage, so this is a conservative estimate: about $1,000 to $3,000 per month in eBay sales through our links within the first 12 months. It should grow as more product groups and users are added.
```

## Integration Details

**Which eBay APIs or Data Feeds you are currently using**
```
Browse API (item_summary/search) on EBAY_US, application token. We run one search per product group every hour, up to 5 pages, filtered to new condition and Buy It Now. About 3,300 calls per day. We use the results only to compute aggregate price numbers (median and quartiles, listing count). We do not store item IDs, titles, images or seller information.
```

## Request Details — eBay API Rate Limit Increase

**What APIs are you requesting a rate limit increase for?**
```
Browse API
```

**How many daily API calls are you requesting?**
```
10,000 calls per day
```

**Why are you requesting this limit increase?**
```
Browse API: We track 101 product groups every hour (up to 200 items per page, up to 5 pages per search), plus one daily check of used listings per product group. This already uses about 3,300 of our 5,000 daily calls. We plan to add more product groups (new GPU and CPU launches, and more SSD and RAM models). We also need room to retry failed searches in the same hour so charts have no gaps. A limit of 10,000 calls per day covers this growth. The hourly schedule and the aggregate-only storage stay the same.
```

## Restricted API Access

비워 둔다(Insights는 이 양식으로 안 된다고 적혀 있음).
