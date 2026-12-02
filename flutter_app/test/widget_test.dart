import 'package:field_service/main.dart';
import 'package:field_service/preview.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('launches in Arabic with named role actions', (tester) async {
    final semantics = tester.ensureSemantics();
    await tester.pumpWidget(const FieldServiceApp());
    await tester.pumpAndSettle();
    final customer = find.text('العميل');
    expect(customer, findsOneWidget);
    expect(Directionality.of(tester.element(customer)), TextDirection.rtl);
    expect(find.bySemanticsLabel(RegExp('الفني')), findsOneWidget);
    expect(find.text('المؤسسة'), findsOneWidget);
    semantics.dispose();
    expect(find.textContaining(RegExp('اشتراك|ترقية|باقات')), findsNothing);
  });

  testWidgets(
    'customer form announces invalid input and formats Arabic amount',
    (tester) async {
      final semantics = tester.ensureSemantics();
      await tester.pumpWidget(const FieldServiceApp());
      await tester.pumpAndSettle();
      await tester.tap(find.text('العميل'));
      await tester.pumpAndSettle();
      final submit = find.text('معاينة العنوان والمبلغ');
      await tester.ensureVisible(submit);
      await tester.tap(submit);
      await tester.pumpAndSettle();
      expect(
        find.bySemanticsLabel(RegExp('أدخل عنوان الخدمة')),
        findsOneWidget,
      );
      final fields = find.byType(TextFormField);
      await tester.enterText(fields.at(0), 'شارع King Road 12');
      await tester.enterText(fields.at(1), '١٢٫٥٠');
      await tester.ensureVisible(submit);
      await tester.tap(submit);
      await tester.pumpAndSettle();
      expect(find.textContaining('شارع King Road 12 ·'), findsOneWidget);
      expect(find.textContaining('ر.س.'), findsOneWidget);
      semantics.dispose();
    },
  );

  testWidgets('role paths and organization profiles stay scoped', (
    tester,
  ) async {
    await tester.pumpWidget(const FieldServiceApp());
    await tester.pumpAndSettle();
    await tester.tap(find.text('الفني'));
    await tester.pumpAndSettle();
    expect(find.text('العروض المسندة'), findsOneWidget);
    expect(find.text('طلبات المؤسسة'), findsNothing);
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await tester.tap(find.text('المؤسسة'));
    await tester.pumpAndSettle();
    expect(find.text('طلبات المؤسسة'), findsOneWidget);
    expect(find.text('سباكة، تكييف'), findsOneWidget);
    await tester.tap(find.byType(DropdownButtonFormField<OrganizationProfile>));
    await tester.pumpAndSettle();
    await tester.tap(find.text('مؤسسة رُبى').last);
    await tester.pumpAndSettle();
    expect(find.text('كهرباء، دهان'), findsOneWidget);
    expect(find.text('سباكة، تكييف'), findsNothing);
    expect(find.textContaining(RegExp('اشتراك|ترقية|باقات')), findsNothing);
  });
}
