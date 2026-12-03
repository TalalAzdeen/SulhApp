import 'package:material_ui/material_ui.dart';

import 'connected_workspace.dart';
import 'preview.dart';

void main() => runApp(const FieldServiceApp());

class FieldServiceApp extends StatelessWidget {
  const FieldServiceApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
    locale: const Locale('ar', 'SA'),
    localizationsDelegates: GlobalMaterialLocalizations.delegates,
    supportedLocales: const [Locale('ar', 'SA')],
    onGenerateTitle: (_) => 'الخدمات الميدانية',
    theme: ThemeData(
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xFF175E52),
        surface: const Color(0xFFF8FAF8),
      ),
      useMaterial3: true,
      inputDecorationTheme: const InputDecorationTheme(
        border: OutlineInputBorder(),
      ),
    ),
    home: ConnectedWorkspace.configured() ?? const PreviewDirectory(),
  );
}
