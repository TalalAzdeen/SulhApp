import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart' show NumberFormat;

enum PreviewRole {
  customer('العميل', 'تحديد الخدمة والعنوان', Icons.home_outlined),
  technician('الفني', 'التوفر والزيارات الميدانية', Icons.handyman_outlined),
  operations('المؤسسة', 'فريق العمل وكتالوج الخدمات', Icons.apartment_outlined);

  const PreviewRole(this.label, this.subtitle, this.icon);
  final String label;
  final String subtitle;
  final IconData icon;
}

// Synthetic profiles for the interface preview. Live memberships and
// organization settings are supplied by the backend in the session task.
class OrganizationProfile {
  const OrganizationProfile(this.name, this.icon, this.services);
  final String name;
  final IconData icon;
  final List<String> services;
}

const previewOrganizations = [
  OrganizationProfile('مؤسسة المدار', Icons.architecture, ['سباكة', 'تكييف']),
  OrganizationProfile('مؤسسة رُبى', Icons.park_outlined, ['كهرباء', 'دهان']),
];

class PreviewDirectory extends StatelessWidget {
  const PreviewDirectory({super.key});

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('الخدمات الميدانية')),
    body: Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 640),
        child: ListView(
          padding: const EdgeInsets.all(24),
          shrinkWrap: true,
          children: [
            Text(
              'معاينة واجهات الحسابات',
              style: Theme.of(context).textTheme.headlineSmall,
            ),
            const SizedBox(height: 8),
            const Text('بيانات تجريبية لمراجعة الواجهات قبل ربط تسجيل الدخول.'),
            const SizedBox(height: 18),
            for (final role in PreviewRole.values)
              Card(
                child: ListTile(
                  leading: Icon(role.icon),
                  title: Text(role.label),
                  subtitle: Text(role.subtitle),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) => PreviewWorkspace(role: role),
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    ),
  );
}

class PreviewWorkspace extends StatefulWidget {
  const PreviewWorkspace({required this.role, super.key});
  final PreviewRole role;

  @override
  State<PreviewWorkspace> createState() => _PreviewWorkspaceState();
}

class _PreviewWorkspaceState extends State<PreviewWorkspace> {
  OrganizationProfile organization = previewOrganizations.first;
  final form = GlobalKey<FormState>();
  String? previewSummary;

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: Text('معاينة حساب ${widget.role.label}')),
    body: Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 640),
        child: ListView(
          padding: const EdgeInsets.all(24),
          children: [
            DropdownButtonFormField<OrganizationProfile>(
              initialValue: organization,
              decoration: const InputDecoration(labelText: 'المؤسسة'),
              items: [
                for (final item in previewOrganizations)
                  DropdownMenuItem(value: item, child: Text(item.name)),
              ],
              onChanged: (value) {
                if (value == null) return;
                setState(() {
                  organization = value;
                  previewSummary = null;
                  form.currentState?.reset();
                });
              },
            ),
            const SizedBox(height: 18),
            Card(
              key: ValueKey(organization.name),
              child: ListTile(
                leading: Icon(organization.icon),
                title: Text(organization.name),
                subtitle: Text(organization.services.join('، ')),
              ),
            ),
            const SizedBox(height: 20),
            switch (widget.role) {
              PreviewRole.customer => _customerFields(),
              PreviewRole.technician => const _EmptyState(
                icon: Icons.event_available,
                label: 'العروض المسندة',
                detail: 'لا توجد زيارات في هذه المعاينة.',
              ),
              PreviewRole.operations => const _EmptyState(
                icon: Icons.assignment_outlined,
                label: 'طلبات المؤسسة',
                detail: 'لا توجد طلبات في طابور المعاينة.',
              ),
            },
          ],
        ),
      ),
    ),
  );

  Widget _customerFields() {
    String address = '';
    num? amount;
    return Form(
      key: form,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          TextFormField(
            decoration: const InputDecoration(labelText: 'عنوان الخدمة'),
            onSaved: (input) => address = input!.trim(),
            validator: (input) =>
                (input ?? '').trim().isEmpty ? 'أدخل عنوان الخدمة.' : null,
          ),
          const SizedBox(height: 12),
          TextFormField(
            decoration: const InputDecoration(labelText: 'المبلغ بالريال'),
            keyboardType: const TextInputType.numberWithOptions(decimal: true),
            validator: (input) => _parseAmount(input) == null
                ? 'أدخل مبلغًا صحيحًا بالريال.'
                : null,
            onSaved: (input) => amount = _parseAmount(input),
          ),
          const SizedBox(height: 16),
          FilledButton(
            onPressed: () {
              if (!form.currentState!.validate()) return;
              form.currentState!.save();
              final formatted = NumberFormat.currency(
                locale: 'ar_SA',
                symbol: 'ر.س.',
                decimalDigits: 2,
              ).format(amount);
              setState(() => previewSummary = '$address · $formatted');
            },
            child: const Text('معاينة العنوان والمبلغ'),
          ),
          if (previewSummary != null)
            Semantics(liveRegion: true, child: Text(previewSummary!)),
        ],
      ),
    );
  }
}

num? _parseAmount(String? input) {
  var normalized = (input ?? '').trim().replaceAll('٫', '.');
  const arabicDigits = '٠١٢٣٤٥٦٧٨٩';
  for (var digit = 0; digit < arabicDigits.length; digit++) {
    normalized = normalized.replaceAll(arabicDigits[digit], '$digit');
  }
  if (!RegExp(r'^\d{1,8}(\.\d{1,2})?$').hasMatch(normalized)) return null;
  return num.tryParse(normalized);
}

class _EmptyState extends StatelessWidget {
  const _EmptyState({
    required this.icon,
    required this.label,
    required this.detail,
  });
  final IconData icon;
  final String label;
  final String detail;

  @override
  Widget build(BuildContext context) =>
      ListTile(leading: Icon(icon), title: Text(label), subtitle: Text(detail));
}
