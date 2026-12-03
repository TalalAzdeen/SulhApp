import 'dart:convert';

import 'package:field_service/connected_workspace.dart';
import 'package:field_service/sulh_api.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  test('an invalidated session notifies its workspace once', () async {
    var status = 403;
    var expirations = 0;
    final api = SulhApi(
      Uri.parse('https://field.example'),
      'fixture-session',
      client: MockClient((_) async => http.Response('', status)),
    )..onSessionExpired = () => expirations++;
    addTearDown(api.close);
    await expectLater(api.accountId(), throwsA(isA<ApiFailure>()));
    expect(expirations, 0);
    status = 401;
    await expectLater(api.accountId(), throwsA(isA<ApiFailure>()));
    await expectLater(api.accountId(), throwsA(isA<ApiFailure>()));
    expect(expirations, 1);
  });

  testWidgets('switches authenticated roles and scoped organization catalogs', (
    tester,
  ) async {
    final requests = <Uri>[];
    var secondRevoked = false;
    final api = SulhApi(
      Uri.parse('https://field.example'),
      'fixture-session',
      client: MockClient((request) async {
        expectSync(request.headers['authorization'], 'Bearer fixture-session');
        final path = request.url.path;
        requests.add(request.url);
        Object data;
        switch (path) {
          case '/v1/memberships':
            data = [
              {
                'organization_id': 'first',
                'role_key': 'operations',
                'display_name': 'مؤسسة النور',
              },
              if (!secondRevoked)
                {
                  'organization_id': 'second',
                  'role_key': 'operations',
                  'display_name': 'مؤسسة السهل',
                },
              {
                'organization_id': 'tech',
                'role_key': 'technician',
                'display_name': 'عضوية الفني',
              },
            ];
          case '/v1/review/technicians/pending-documents':
            return http.Response('', 403);
          case '/v1/me':
            data = {'id': 'account'};
          case '/v1/technician-profile':
            data = {'state': 'approved'};
          case '/v1/technician-offers':
            data = [];
          case '/v1/orders':
            final scope = request.url.queryParameters['scope'];
            final organization = request.url.queryParameters['organization'];
            final reference = switch (scope) {
              'customer' => 'PERSONAL',
              'technician' => 'ASSIGNED',
              _ => organization!.toUpperCase(),
            };
            data = {
              'items': [
                {
                  'id': reference,
                  'reference': reference,
                  'status': 'requested',
                },
              ],
            };
          case '/v1/organizations/first/settings':
            data = {
              'identity': {
                'display_name': 'مؤسسة النور',
                'logo_url': 'https://field.example/first.png',
              },
              'services': [
                {'label_ar': 'التكييف', 'active': true},
                {'label_ar': 'خدمة متوقفة', 'active': false},
              ],
            };
          case '/v1/organizations/second/settings':
            data = {
              'identity': {
                'display_name': 'مؤسسة السهل',
                'logo_url': 'https://field.example/second.png',
              },
              'services': [
                {'label_ar': 'الكهرباء', 'active': true},
              ],
            };
          default:
            fail('Unexpected request ${request.url}');
        }
        return http.Response(
          jsonEncode(data),
          200,
          headers: {'content-type': 'application/json'},
        );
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
    expect(find.text('الطلب PERSONAL'), findsOneWidget);
    expect(find.text('طلبات المؤسسة'), findsNothing);

    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.text('الفني'));
    await tester.pumpAndSettle();
    expect(find.text('ملف الفني معتمد'), findsOneWidget);
    expect(find.text('العروض المسندة'), findsOneWidget);
    expect(find.text('الطلب ASSIGNED'), findsOneWidget);
    expect(find.text('الطلب PERSONAL'), findsNothing);

    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.text('المؤسسة'));
    await tester.pumpAndSettle();
    expect(find.text('التكييف'), findsOneWidget);
    expect(find.text('خدمة متوقفة'), findsNothing);
    expect(find.text('الطلب FIRST'), findsOneWidget);
    expect(
      (tester.widget<Image>(find.byType(Image)).image as NetworkImage).url,
      endsWith('/first.png'),
    );

    await tester.tap(find.byType(DropdownButtonFormField<String>));
    await tester.pumpAndSettle();
    expect(find.text('عضوية الفني'), findsNothing);
    await tester.tap(find.text('مؤسسة السهل').last);
    await tester.pumpAndSettle();
    expect(find.text('الكهرباء'), findsOneWidget);
    expect(find.text('التكييف'), findsNothing);
    expect(find.text('الطلب SECOND'), findsOneWidget);
    expect(find.text('الطلب FIRST'), findsNothing);
    expect(
      (tester.widget<Image>(find.byType(Image)).image as NetworkImage).url,
      endsWith('/second.png'),
    );
    expect(find.textContaining(RegExp('باقات|ترقية|اشتراك')), findsNothing);
    expect(
      requests
          .where((request) => request.path == '/v1/orders')
          .map((uri) => uri.queryParameters),
      [
        {'scope': 'customer'},
        {'scope': 'technician'},
        {'scope': 'organization', 'organization': 'first'},
        {'scope': 'organization', 'organization': 'second'},
      ],
    );
    secondRevoked = true;
    final refresh = tester
        .state<RefreshIndicatorState>(find.byType(RefreshIndicator))
        .show();
    await tester.pumpAndSettle();
    await refresh;
    expect(find.text('الكهرباء'), findsNothing);
    expect(find.text('الطلب SECOND'), findsNothing);
    expect(find.text('إعادة المحاولة'), findsOneWidget);
  });
}
