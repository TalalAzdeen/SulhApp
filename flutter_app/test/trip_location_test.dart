import 'dart:convert';

import 'package:field_service/sulh_api.dart';
import 'package:field_service/trip_location.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const channel = MethodChannel('test/sulh/location');
  final messenger =
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;

  for (final scenario in [
    (
      accuracy: 'denied',
      enabled: true,
      message: 'لم يُمنح إذن الموقع. يمكنك منحه من إعدادات التطبيق.',
    ),
    (
      accuracy: 'precise',
      enabled: false,
      message: 'خدمة الموقع متوقفة. فعّلها من إعدادات الهاتف.',
    ),
  ]) {
    testWidgets(
      'permission ${scenario.accuracy} and location ${scenario.enabled}',
      (tester) async {
        final requests = <http.Request>[];
        final api = SulhApi(
          Uri.https('example.test'),
          'test',
          client: MockClient((request) async {
            requests.add(request);
            return http.Response('{"status":"en_route"}', 200);
          }),
        );
        addTearDown(api.close);
        final calls = <String>[];
        messenger.setMockMethodCallHandler(channel, (call) async {
          calls.add(call.method);
          return {'accuracy': scenario.accuracy, 'enabled': scenario.enabled};
        });
        addTearDown(() => messenger.setMockMethodCallHandler(channel, null));

        await tester.pumpWidget(
          MaterialApp(
            home: TripLocation(api: api, order: 'order', channel: channel),
          ),
        );
        await tester.pumpAndSettle();
        expect(calls, isEmpty);
        await tester.tap(find.text('السماح بمشاركة الموقع'));
        await tester.pumpAndSettle();

        expect(find.text(scenario.message), findsOneWidget);
        expect(calls, ['request']);
        expect(requests.map((r) => r.url.path), ['/v1/orders/order']);
      },
    );
  }

  testWidgets(
    'approximate consent publishes and stop closes the server session',
    (tester) async {
      final requests = <http.Request>[];
      final api = SulhApi(
        Uri.https('example.test'),
        'test',
        client: MockClient((request) async {
          requests.add(request);
          return switch (request.url.path) {
            '/v1/orders/order' => http.Response('{"status":"en_route"}', 200),
            '/v1/orders/order/tracking' => http.Response(
              '{"session_id":"session","last_sequence":7}',
              200,
            ),
            _ => http.Response('', 204),
          };
        }),
      );
      addTearDown(api.close);
      final calls = <String>[];
      messenger.setMockMethodCallHandler(channel, (call) async {
        calls.add(call.method);
        return switch (call.method) {
          'request' => {'accuracy': 'approximate', 'enabled': true},
          'position' => {
            'latitude': 24.7,
            'longitude': 46.7,
            'accuracy': 2700.0,
            'timestamp': 1796284800000,
          },
          _ => null,
        };
      });
      addTearDown(() => messenger.setMockMethodCallHandler(channel, null));

      await tester.pumpWidget(
        MaterialApp(
          home: TripLocation(api: api, order: 'order', channel: channel),
        ),
      );
      await tester.pumpAndSettle();
      expect(calls, isEmpty);
      await tester.tap(find.text('السماح بمشاركة الموقع'));
      await tester.pumpAndSettle();

      expect(find.text('دقة الموقع تقريبية'), findsOneWidget);
      expect(find.textContaining('بدأت المشاركة الساعة'), findsOneWidget);
      final point = requests.singleWhere((r) => r.method == 'POST');
      expect(point.url.path, '/v1/orders/order/tracking/session/points');
      expect(jsonDecode(point.body), {
        'sequence': 8,
        'captured_at': DateTime.fromMillisecondsSinceEpoch(
          1796284800000,
          isUtc: true,
        ).toIso8601String(),
        'latitude': 24.7,
        'longitude': 46.7,
        'accuracy_meters': 2700.0,
      });

      await tester.tap(find.text('إيقاف مشاركة الموقع'));
      await tester.pumpAndSettle();
      await tester.pump(const Duration(seconds: 20));
      expect(find.text('أوقفت مشاركة الموقع لهذه الرحلة.'), findsOneWidget);
      expect(
        requests.singleWhere((r) => r.method == 'DELETE').url.path,
        '/v1/orders/order/tracking/session',
      );
      expect(calls, ['request', 'position', 'cancel']);
    },
  );
}
