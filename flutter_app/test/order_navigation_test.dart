import 'dart:convert';

import 'package:field_service/connected_workspace.dart';
import 'package:field_service/order_navigation.dart';
import 'package:field_service/sulh_api.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:material_ui/material_ui.dart';

const first = '54b93c36-6d45-4e03-abae-a01f1f8a8fc9';
const second = 'ffbcf075-09fb-490c-898f-e3c742937049';

http.Response jsonResponse(Object value) => http.Response(
  jsonEncode(value),
  200,
  headers: {'content-type': 'application/json; charset=utf-8'},
);

void main() {
  test('order links only accept one UUID in the app route', () {
    expect(orderIdFromLink('sulhapp://orders/$second'), second);
    for (final invalid in [
      null,
      'https://orders/$second',
      'sulhapp://other/$second',
      'sulhapp://orders/not-an-id',
      'sulhapp://orders/$second/other',
      'sulhapp://orders/$second?redirect=https://example.test',
      'sulhapp://someone@orders/$second',
      'sulhapp://orders:8443/$second',
    ]) {
      expect(orderIdFromLink(invalid), isNull);
    }
  });

  testWidgets(
    'queued links wait for login and denied orders never open a fallback',
    (tester) async {
      const linkChannel = MethodChannel('sulh/order_links');
      const authChannel = MethodChannel(
        'crossingthestreams.io/flutter_appauth',
      );
      final messenger =
          TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
      messenger.setMockMethodCallHandler(
        linkChannel,
        (_) async => 'sulhapp://orders/$second',
      );
      messenger.setMockMethodCallHandler(authChannel, (call) async {
        expect(call.method, 'authorizeAndExchangeCode');
        expect((call.arguments as Map)['promptValues'], ['login']);
        return {'accessToken': 'fixture'};
      });
      addTearDown(() {
        messenger.setMockMethodCallHandler(linkChannel, null);
        messenger.setMockMethodCallHandler(authChannel, null);
      });
      final requested = <String>[];
      final api = SulhApi(
        Uri.https('example.test'),
        'local-token',
        expiresAt: DateTime.now().add(const Duration(minutes: 5)),
        client: MockClient((request) async {
          final path = request.url.path;
          requested.add(path);
          return switch (path) {
            '/v1/memberships' => jsonResponse([]),
            '/v1/orders/$second' => http.Response('', 404),
            _ => http.Response('', 403),
          };
        }),
      );
      await tester.pumpWidget(
        MaterialApp(
          home: ConnectedWorkspace(
            origin: Uri.https('example.test'),
            issuer: Uri.https('identity.example.test'),
            clientId: 'android',
            exchangeSession: (origin, token) async {
              expect(token, 'fixture');
              return api;
            },
          ),
        ),
      );
      await tester.pumpAndSettle();
      expect(requested, isEmpty);
      await tester.tap(find.text('تسجيل الدخول'));
      await tester.pumpAndSettle();
      expect(find.text('الطلب غير متاح لهذا الحساب.'), findsOneWidget);
      expect(requested.where((path) => path.startsWith('/v1/orders')), [
        '/v1/orders/$second',
      ]);
      await tester.pumpWidget(const SizedBox());
    },
  );

  testWidgets('customer list and notification open the exact second order', (
    tester,
  ) async {
    final requested = <String>[];
    final orderOne = {'id': first, 'reference': 'FIRST', 'status': 'requested'};
    final orderTwo = {
      'id': second,
      'reference': 'SECOND',
      'status': 'assigned',
    };
    final api = SulhApi(
      Uri.https('example.test'),
      'test',
      client: MockClient((request) async {
        final path = request.url.path;
        if (request.method == 'PUT' &&
            path.startsWith('/v1/notification-devices/')) {
          return jsonResponse({'order_events': true, 'payment_events': true});
        }
        if (path.endsWith('/notifications')) {
          return jsonResponse([
            {
              'order_id': second,
              'order_state': 'assigned',
              'event_type': 'order.changed',
              'id': 17,
            },
          ]);
        }
        if (path.endsWith('/ack')) {
          requested.add(path);
          return http.Response('', 204);
        }
        if (path.startsWith('/v1/orders/')) requested.add(path);
        return switch (path) {
          '/v1/memberships' => jsonResponse([]),
          '/v1/orders' => jsonResponse({
            'items': [orderOne, orderTwo],
          }),
          '/v1/orders/$second' => jsonResponse(orderTwo),
          _ => http.Response('', 403),
        };
      }),
    );
    addTearDown(api.close);

    await tester.pumpWidget(
      MaterialApp(
        home: AccountHome(api: api, onSignOut: () {}),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('العميل'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('الطلب SECOND'));
    await tester.pumpAndSettle();
    expect(find.text('الطلب SECOND'), findsOneWidget);
    expect(requested, ['/v1/orders/$second']);
    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('إشعارات الطلبات'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('تم الإسناد'));
    await tester.pumpAndSettle();

    expect(find.text('الطلب SECOND'), findsOneWidget);
    expect(requested.where((path) => path.startsWith('/v1/orders/')), [
      '/v1/orders/$second',
      '/v1/orders/$second',
    ]);
    expect(
      requested.where((path) => path.endsWith('/notifications/17/ack')),
      hasLength(1),
    );
  });
}
