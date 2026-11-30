-- 상품 번호(ePID) 그림자 수집(11/30, docs/design-epid.md 1단계). 화면에 나가는 시세는 아직 바꾸지 않는다.

-- 투표: 칩셋 X 검색에서 상품 번호 E가 붙은 글을 볼 때마다, 제목 규칙이 고른 종목(못 고르면 '')에 글 수를 더한다.
-- 저장하는 것은 eBay 카탈로그 번호와 우리 종목 키, 개수뿐(판매 글 번호·제목·판매자는 저장하지 않음).
create table product_vote (
    epid         varchar(20)  not null,
    chipset_key  varchar(60)  not null,
    ticker_key   varchar(120) not null,   -- 제목 규칙이 고른 가장 깊은 종목, 버렸으면 ''
    listings     int          not null,   -- 지금까지 본 글 수
    runs         int          not null,   -- 이 조합을 본 수집 횟수
    last_seen    timestamptz  not null,
    primary key (epid, chipset_key, ticker_key)
);

-- 품질: 칩셋마다 매시간, 제목 규칙(지금)과 번호 규칙(A: 번호 우선 + 번호 없으면 제목, B: 번호만)이 얼마나 다른지.
create table quality_check (
    hour           timestamptz  not null,
    chipset_key    varchar(60)  not null,
    listings       int          not null,   -- 달러 글(같은 판매자·같은 가격 한 번)
    with_epid      int          not null,   -- 그중 상품 번호가 붙은 글
    epid_decided   int          not null,   -- 번호 표로 판단이 난 글(이 칩셋 제품 / 아님)
    epid_agree     int          not null,   -- 그중 제목 규칙과 답이 같은 글
    epid_adds      int          not null,   -- 번호는 이 칩셋인데 제목 규칙이 버린 글
    epid_removes   int          not null,   -- 번호는 아닌데 제목 규칙이 넣은 글(3070·부품 글 같은 것)
    title_count    int          not null,
    title_price    bigint,                  -- 지금 방식 대표가(센트)
    a_count        int          not null,
    a_price        bigint,
    b_count        int          not null,
    b_price        bigint,
    primary key (hour, chipset_key)
);
