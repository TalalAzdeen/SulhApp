import 'dart:convert';

import 'package:field_service/media_screen.dart';
import 'package:field_service/sulh_api.dart';
import 'package:file_selector/file_selector.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:material_ui/material_ui.dart';

const _id = '0cc90ae3-3db7-4128-b1af-ea4e6dc219e1';
const _url = '/v1/attachments/$_id';
const _grantPath = '$_url/download/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa';
final _png = base64Decode(
  'iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAFklEQVR4nGNkaGhgYGBgYmBgYGBgAAALqgEE5z0TngAAAABJRU5ErkJggg==',
);

void main() {
  testWidgets('a selected order image is uploaded, reopened and removed', (
    tester,
  ) async {
    const collection = '/v1/orders/example-order/attachments';
    var saved = false;
    var downloaded = false;
    final api = SulhApi(
      Uri.parse('https://sulh.example'),
      'fixture-session',
      client: MockClient((request) async {
        expect(request.headers['authorization'], 'Bearer fixture-session');
        switch ((request.method, request.url.path)) {
          case ('GET', collection):
            return http.Response(
              jsonEncode(
                saved
                    ? [
                        {
                          'id': _id,
                          'phase': 'before',
                          'media_type': 'image/png',
                          'can_remove': true,
                        },
                      ]
                    : [],
              ),
              200,
            );
          case ('POST', collection):
            expect(request.url.queryParameters['phase'], 'before');
            expect(request.headers['content-type'], 'image/png');
            expect(request.bodyBytes, _png);
            saved = true;
            return http.Response('{}', 201);
          case ('POST', '$_url/download-link'):
            return http.Response(
              jsonEncode({'download_path': _grantPath}),
              201,
            );
          case ('GET', _grantPath):
            downloaded = true;
            return http.Response.bytes(
              _png,
              200,
              headers: {'content-type': 'image/png'},
            );
          case ('DELETE', _url):
            saved = false;
            return http.Response('', 204);
          default:
            return http.Response('{}', 404);
        }
      }),
    );
    addTearDown(api.close);
    await tester.pumpWidget(
      MaterialApp(
        home: MediaScreen(
          api: api,
          order: 'example-order',
          pick: () async =>
              XFile.fromData(_png, path: 'before.png', name: 'before.png'),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('لا توجد مرفقات.'), findsOneWidget);
    await tester.tap(find.text('إرفاق صورة اختياريًا'));
    await tester.pumpAndSettle();
    expect(saved, isTrue);
    expect(find.text('تم رفع الصورة.'), findsOneWidget);
    await tester.tap(find.text('image/png'));
    await tester.pumpAndSettle();
    expect(downloaded, isTrue);
    expect(find.text('معاينة الصورة'), findsOneWidget);
    await tester.tap(find.text('إغلاق'));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('حذف الصورة'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('حذف'));
    await tester.pumpAndSettle();
    expect(saved, isFalse);
    expect(find.text('لا توجد مرفقات.'), findsOneWidget);
  });

  testWidgets('approval only follows an explicit reviewer confirmation', (
    tester,
  ) async {
    var approvals = 0;
    final api = SulhApi(
      Uri.parse('https://sulh.example'),
      'reviewer-session',
      client: MockClient((request) async {
        if (request.method == 'GET') {
          return http.Response(
            jsonEncode([
              {'id': _id, 'media_type': 'image/png', 'can_remove': false},
            ]),
            200,
          );
        }
        expect(request.url.path, '/v1/review/technicians/applicant/approve');
        approvals++;
        return http.Response('{}', 200);
      }),
    );
    addTearDown(api.close);
    await tester.pumpWidget(
      MaterialApp(
        home: Builder(
          builder: (context) {
            return Scaffold(
              body: TextButton(
                onPressed: () => Navigator.push<bool>(
                  context,
                  MaterialPageRoute(
                    builder: (context) => MediaScreen(
                      api: api,
                      technician: 'applicant',
                      canUpload: false,
                      approve: true,
                    ),
                  ),
                ),
                child: const Text('فتح المراجعة'),
              ),
            );
          },
        ),
      ),
    );
    await tester.tap(find.text('فتح المراجعة'));
    await tester.pumpAndSettle();
    expect(approvals, 0);
    expect(find.text('إرفاق صورة اختياريًا'), findsNothing);
    await tester.tap(find.text('اعتماد الفني'));
    await tester.pumpAndSettle();
    expect(approvals, 0);
    await tester.tap(find.text('اعتماد'));
    await tester.pumpAndSettle();
    expect(approvals, 1);
  });
}
