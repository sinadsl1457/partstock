// 화면 흐름: 시세 목록 → 종목 차트 → 별 → 관심 탭. 가짜 저장소(실제 API 응답 예시)로 앱 전체를 띄운다.
import 'dart:async';

import 'package:flutter/foundation.dart' show debugDefaultTargetPlatformOverride;
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';
import 'package:partstock/app.dart';
import 'package:partstock/core/di/injection.dart';
import 'package:partstock/core/network/app_failure.dart';
import 'package:partstock/core/push/push_service.dart';
import 'package:partstock/core/router/app_router.dart';
import 'package:partstock/features/alerts/data/alert_models.dart';
import 'package:partstock/features/alerts/presentation/alerts_cubit.dart';
import 'package:partstock/features/board/data/board_filter_repository.dart';
import 'package:partstock/features/board/presentation/board_cubit.dart';
import 'package:partstock/features/market/data/market_models.dart';
import 'package:partstock/features/market/data/market_repository.dart';
import 'package:partstock/features/movers/presentation/movers_cubit.dart';
import 'package:partstock/features/settings/data/settings_repository.dart';
import 'package:partstock/features/settings/presentation/settings_cubit.dart';
import 'package:partstock/features/ticker/presentation/ticker_cubit.dart';
import 'package:partstock/features/watchlist/data/watchlist_repository.dart';
import 'package:partstock/features/watchlist/presentation/watch_prices_cubit.dart';
import 'package:partstock/features/watchlist/presentation/watchlist_cubit.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../helpers/fakes.dart';
import '../helpers/fixtures.dart';

late MockAlertsRepo alertsRepo;

Future<MockMarketRepo> setUpDi() async {
  await getIt.reset();
  SharedPreferences.setMockInitialValues({});
  final prefs = await SharedPreferences.getInstance();
  final repo = MockMarketRepo();
  alertsRepo = MockAlertsRepo();
  when(
    () => alertsRepo.registerDevice(
      any(),
      platform: any(named: 'platform'),
      locale: any(named: 'locale'),
    ),
  ).thenAnswer((_) async {});
  when(() => alertsRepo.list(any())).thenAnswer((_) async => []);
  final push = FakePush();
  final alerts = AlertsCubit(push, alertsRepo);
  await alerts.start('ko');
  getIt
    ..registerSingleton<MarketRepository>(repo)
    ..registerSingleton<PushService>(push)
    ..registerSingleton(alerts)
    ..registerSingleton(WatchlistCubit(WatchlistRepository(prefs)))
    ..registerSingleton(SettingsCubit(SettingsRepository(prefs)))
    ..registerFactory(() => BoardCubit(repo, BoardFilterRepository(prefs)))
    ..registerFactory(() => MoversCubit(repo))
    ..registerFactory(() => WatchPricesCubit(repo))
    ..registerFactoryParam<TickerCubit, String, void>((key, _) => TickerCubit(repo, key));
  return repo;
}

void main() {
  setUpAll(() {
    registerFallbackValue(Category.gpu);
    registerFallbackValue(ChartRange.d1);
    registerFallbackValue(AlertDirection.below);
  });

  testWidgets('목록에서 종목을 누르면 차트, 별을 누르면 관심 탭에 나온다', (tester) async {
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async => boardFixture());
    when(() => repo.ticker(any())).thenAnswer((_) async => tickerFixture());
    when(() => repo.chart(any(), any())).thenAnswer((i) async => chartFixture(i.positionalArguments[1] as ChartRange));
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    // 기본 테스트 화면(800×600)은 작아서 아래쪽 목록이 안 만들어진다 → 에뮬레이터와 같은 폰 크기
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();

    expect(find.text('RTX 5070 Ti'), findsOneWidget);
    // 글이 적은 종목(RTX 5050 글 15개)만 표본 적음
    expect(find.text('글 68'), findsOneWidget);
    await tester.scrollUntilVisible(find.text('RTX 5050'), 300, scrollable: find.byType(Scrollable).last);
    expect(find.text('글 15 · 표본 적음'), findsOneWidget);
    await tester.scrollUntilVisible(find.text('RTX 5070 Ti'), -300, scrollable: find.byType(Scrollable).last);
    await tester.tap(find.text('RTX 5070 Ti'));
    await tester.pumpAndSettle();

    // 차트 화면: 원화 대표가, 기간 버튼, 제조사 목록
    expect(find.textContaining('만원'), findsWidgets);
    expect(find.text('1주'), findsOneWidget);
    expect(find.text('제조사별'), findsOneWidget);

    await tester.tap(find.text('1주'));
    await tester.pumpAndSettle();
    verify(() => repo.chart('rtx-5070-ti', ChartRange.w1)).called(1);

    await tester.tap(find.byTooltip('관심 종목에 추가'));
    await tester.pumpAndSettle();
    expect(find.byTooltip('관심 종목에서 빼기'), findsOneWidget);

    await tester.tap(find.byType(BackButtonIcon));
    await tester.pumpAndSettle();
    await tester.tap(find.text('관심'));
    await tester.pumpAndSettle();
    expect(find.text('RTX 5070 Ti'), findsOneWidget);
  });

  testWidgets('시세 목록을 왼쪽으로 밀면 다음 분류 탭, 오른쪽으로 밀면 이전 탭(급등락까지)', (tester) async {
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(Category.gpu)).thenAnswer((_) async => boardFixture());
    when(() => repo.board(Category.ram)).thenAnswer((_) async => boardFixture('board_ram'));
    when(() => repo.board(Category.cpu)).thenAnswer((_) async => boardFixture('board_cpu'));
    when(() => repo.board(Category.ssd)).thenAnswer((_) async => boardFixture('board_ssd'));
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();

    Future<void> swipe(double dx) async {
      await tester.fling(find.byType(PageView), Offset(dx, 0), 1200);
      await tester.pumpAndSettle();
    }

    // 맨 앞(VGA)에서 오른쪽으로 밀면 그대로
    await swipe(300);
    expect(find.text('RTX 5070 Ti'), findsOneWidget);

    // 네 분류는 시작할 때 한꺼번에 받았다. 밀어서 넘기면 바로 보이고 다시 받지 않으며 업데이트 시각도 그대로
    for (final c in Category.values) {
      verify(() => repo.board(c)).called(1);
    }
    final pill = tester.widget<Text>(find.textContaining('업데이트')).data;
    for (final name in ['DDR5 16GB', 'Ryzen 9 9950X3D', 'Samsung 990 PRO 1TB']) {
      await swipe(-300);
      expect(find.text(name), findsWidgets);
      expect(find.byType(CircularProgressIndicator), findsNothing);
      expect(tester.widget<Text>(find.textContaining('업데이트')).data, pill);
    }
    verifyNever(() => repo.board(any()));
    await swipe(-300);
    expect(find.text('급등 TOP 5'), findsOneWidget);
    // 맨 끝(급등락)에서 왼쪽으로 밀면 그대로
    await swipe(-300);
    expect(find.text('급등 TOP 5'), findsOneWidget);

    await swipe(300);
    expect(find.text('급등 TOP 5'), findsNothing);
    expect(find.text('종목 · 미국 eBay 기준'), findsOneWidget);
  });

  testWidgets('위 탭에서 멀리 있는 탭(SSD)을 누르면 미끄러져 가고, 이미 받아 둔 목록이라 다시 받지 않는다', (tester) async {
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((i) async {
      final c = i.positionalArguments[0] as Category;
      return boardFixture(c == Category.gpu ? 'board_gpu' : 'board_${c.name}');
    });
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('SSD'));
    await tester.pumpAndSettle();

    verify(() => repo.board(any())).called(4); // 시작할 때 네 분류 한 번씩뿐
    expect(find.text('RTX 5070 Ti'), findsNothing);
    expect(find.text('Samsung 990 PRO 1TB'), findsWidgets);
  });

  testWidgets('새로 받는 동안 업데이트 표시에 도는 표시와 "시세 받는 중", 다 받으면 수집 시각으로 바뀐다', (tester) async {
    final repo = await setUpDi();
    final gpu = Completer<Board>();
    when(() => repo.cachedBoard(any())).thenAnswer((_) => boardFixture()); // 저장된 목록은 먼저 보인다
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async => boardFixture());
    when(() => repo.board(Category.gpu)).thenAnswer((_) => gpu.future);
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 300));
    expect(find.text('RTX 5070 Ti'), findsOneWidget);
    expect(find.byKey(const Key('board-updating')), findsOneWidget);
    expect(find.text('시세 받는 중'), findsOneWidget);
    expect(find.textContaining('업데이트'), findsNothing);

    gpu.complete(boardFixture());
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('board-updating')), findsNothing);
    expect(find.text('시세 받는 중'), findsNothing);
    final updated = boardFixture().updatedAt!.toLocal();
    final hm = '${updated.hour.toString().padLeft(2, '0')}:${updated.minute.toString().padLeft(2, '0')}';
    expect(find.text('$hm 업데이트'), findsOneWidget);
  });

  testWidgets('시세판에서 빠진 중고 위주 종목은 관심 탭에 "중고 위주", 차트 화면에 이유를 보여 준다', (tester) async {
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async => boardFixture());
    when(() => repo.ticker(any())).thenAnswer((_) async => tickerFixture().copyWith(usedMarket: true));
    when(() => repo.chart(any(), any())).thenAnswer((i) async => chartFixture(i.positionalArguments[1] as ChartRange));
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('RTX 5070 Ti'));
    await tester.pumpAndSettle();
    expect(find.textContaining('남은 새 글은 비싼 재고라'), findsOneWidget);

    await tester.tap(find.byTooltip('관심 종목에 추가'));
    await tester.pumpAndSettle();
    await tester.tap(find.byType(BackButtonIcon));
    await tester.pumpAndSettle();
    await tester.tap(find.text('관심'));
    await tester.pumpAndSettle();
    expect(find.text('중고 위주'), findsOneWidget);
  });

  testWidgets('처음부터 연결이 안 되면 안내와 다시 시도, 다시 시도하면 목록', (tester) async {
    final repo = await setUpDi();
    var fail = true;
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async {
      if (fail) throw const NetworkFailure();
      return boardFixture();
    });
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    // 기본 테스트 화면(800×600)은 작아서 아래쪽 목록이 안 만들어진다 → 에뮬레이터와 같은 폰 크기
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();
    expect(find.text('인터넷에 연결할 수 없습니다.'), findsOneWidget);

    fail = false;
    await tester.tap(find.text('다시 시도'));
    await tester.pumpAndSettle();
    expect(find.text('RTX 5090'), findsOneWidget);
  });

  testWidgets('종 버튼 → 목표가 창 → 알림 켜기 → 차트와 관심 탭에 알림이 보인다', (tester) async {
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async => boardFixture());
    when(() => repo.ticker(any())).thenAnswer((_) async => tickerFixture());
    when(() => repo.chart(any(), any())).thenAnswer((i) async => chartFixture(i.positionalArguments[1] as ChartRange));
    when(() => repo.ticker(any())).thenAnswer((_) async => tickerFixture());
    when(() => alertsRepo.create(any(), any(), any(), any())).thenAnswer(
      (i) async => PriceAlert(
        id: 7,
        tickerKey: i.positionalArguments[1] as String,
        tickerName: 'RTX 5070 Ti',
        direction: i.positionalArguments[2] as AlertDirection,
        targetCents: i.positionalArguments[3] as int,
        createdAt: DateTime.utc(2026, 11, 22),
      ),
    );
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.625;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('RTX 5070 Ti'));
    await tester.pumpAndSettle();

    await tester.tap(find.byTooltip('목표가 알림'));
    await tester.pumpAndSettle();
    expect(find.text('알림 켜기'), findsOneWidget);
    await tester.tap(find.text('알림 켜기'));
    await tester.pumpAndSettle();

    // 기본: 지금보다 5% 낮은 가격, 이하
    final call = verify(() => alertsRepo.create('token-1', 'rtx-5070-ti', AlertDirection.below, captureAny()));
    call.called(1);
    final p25 = tickerFixture().price!.priceCents;
    expect((call.captured.single as int) / p25, closeTo(0.95, 0.001));
    expect(find.text('알림을 켰습니다'), findsOneWidget);
    expect(find.byIcon(Icons.notifications_active_outlined), findsOneWidget); // 현재가 아래 알림 표시

    await tester.tap(find.byType(BackButtonIcon));
    await tester.pumpAndSettle();
    await tester.tap(find.text('관심'));
    await tester.pumpAndSettle();
    expect(find.text('목표가 알림'), findsOneWidget);
    expect(find.textContaining('이하'), findsOneWidget);
  });

  // 11/22 사용자 발견: iOS에서 종목 차트를 왼쪽 끝에서 오른쪽으로 밀어도 뒤로 안 감.
  // go_router 18이 Flutter 기본 MaterialApp을 못 알아봐서 모든 화면이 전환 없는 페이지였다
  testWidgets('iOS: 종목 차트에서 왼쪽 끝을 오른쪽으로 밀면 목록으로 돌아간다', (tester) async {
    debugDefaultTargetPlatformOverride = TargetPlatform.iOS;
    final repo = await setUpDi();
    when(() => repo.cachedBoard(any())).thenReturn(null);
    when(() => repo.movers()).thenAnswer((_) async => moversFixture());
    when(() => repo.board(any())).thenAnswer((_) async => boardFixture());
    when(() => repo.ticker(any())).thenAnswer((_) async => tickerFixture());
    when(() => repo.chart(any(), any())).thenAnswer((i) async => chartFixture(i.positionalArguments[1] as ChartRange));
    tester.platformDispatcher.localesTestValue = const [Locale('ko')];
    addTearDown(tester.platformDispatcher.clearLocalesTestValue);
    tester.view.physicalSize = const Size(1179, 2556); // iPhone 크기
    tester.view.devicePixelRatio = 3;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(PartstockApp(router: createRouter(initialLocation: '/board')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('RTX 5070 Ti'));
    await tester.pumpAndSettle();
    expect(find.text('제조사별'), findsOneWidget);

    // 화면 왼쪽 끝(5px)에서 오른쪽으로 길게
    final g = await tester.startGesture(const Offset(5, 400));
    for (var i = 0; i < 10; i++) {
      await g.moveBy(const Offset(30, 0));
      await tester.pump(const Duration(milliseconds: 16));
    }
    await g.up();
    await tester.pumpAndSettle();

    expect(find.text('제조사별'), findsNothing);
    expect(find.text('RTX 5090'), findsOneWidget);
    debugDefaultTargetPlatformOverride = null;
  });
}
