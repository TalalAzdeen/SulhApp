import 'package:field_service/main.dart' as app;
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();
  testWidgets('starts and opens the customer preview', (tester) async {
    app.main();
    await tester.pumpAndSettle();
    expect(find.text('معاينة واجهات الحسابات'), findsOneWidget);
    await tester.tap(find.text('العميل'));
    await tester.pumpAndSettle();
    expect(find.text('معاينة العنوان والمبلغ'), findsOneWidget);
  });
}
