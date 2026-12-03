import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter_appauth/flutter_appauth.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'media_screen.dart';
import 'order_navigation.dart';
import 'sulh_api.dart';
import 'trip_location.dart';

class ConnectedWorkspace extends StatefulWidget {
  const ConnectedWorkspace({
    required this.origin,
    required this.issuer,
    required this.clientId,
    this.exchangeSession = SulhApi.exchange,
    super.key,
  });

  static const _origin = String.fromEnvironment('SULH_API_ORIGIN');
  static const _issuer = String.fromEnvironment('SULH_OIDC_ISSUER');
  static const _clientId = String.fromEnvironment('SULH_OIDC_CLIENT_ID');

  static ConnectedWorkspace? configured() {
    if (kIsWeb ||
        defaultTargetPlatform != TargetPlatform.android ||
        _clientId.isEmpty) {
      return null;
    }
    final api = Uri.tryParse(_origin);
    final issuer = Uri.tryParse(_issuer);
    bool trusted(Uri? uri) =>
        uri != null &&
        uri.scheme == 'https' &&
        uri.host.isNotEmpty &&
        uri.userInfo.isEmpty &&
        !uri.hasQuery &&
        !uri.hasFragment;
    if (!trusted(api) || !trusted(issuer)) return null;
    return ConnectedWorkspace(
      origin: api!,
      issuer: issuer!,
      clientId: _clientId,
    );
  }

  final Uri origin;
  final Uri issuer;
  final String clientId;
  final Future<SulhApi> Function(Uri, String) exchangeSession;

  @override
  State<ConnectedWorkspace> createState() => _ConnectedWorkspaceState();
}

class _ConnectedWorkspaceState extends State<ConnectedWorkspace>
    with WidgetsBindingObserver {
  static const _links = MethodChannel('sulh/order_links');
  SulhApi? _api;
  String? _pendingOrder;
  Timer? _expiration;
  bool _busy = false;
  String? _message;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _links.setMethodCallHandler((call) async {
      if (call.method == 'linkPending') await _readOrderLink();
    });
    unawaited(_readOrderLink());
  }

  Future<void> _readOrderLink() async {
    try {
      final id = orderIdFromLink(await _links.invokeMethod<String>('takeLink'));
      if (!mounted || id == null) return;
      _pendingOrder = id;
      _openPendingOrder();
    } on MissingPluginException {
      // The Android bridge owns incoming links.
    }
  }

  void _openPendingOrder() {
    final id = _pendingOrder;
    final api = _api;
    if (id == null || api == null) return;
    _pendingOrder = null;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || !identical(_api, api)) return;
      Navigator.of(context).push<void>(
        MaterialPageRoute(
          builder: (_) => LinkedOrder(api: api, id: id),
        ),
      );
    });
    WidgetsBinding.instance.ensureVisualUpdate();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _api?.accountId().ignore();
  }

  void _expire(SulhApi api) {
    if (!mounted || !identical(_api, api)) return;
    _discardWorkspace(message: 'انتهت الجلسة. سجّل الدخول من جديد.');
    api.close();
  }

  void _discardWorkspace({required String? message, bool signingOut = false}) {
    _expiration?.cancel();
    imageCache.clear();
    imageCache.clearLiveImages();
    Navigator.of(context).popUntil((route) => route.isFirst);
    setState(() {
      _api = null;
      _pendingOrder = null;
      _busy = signingOut;
      _message = message;
    });
  }

  Future<void> _login() async {
    setState(() {
      _busy = true;
      _message = null;
    });
    try {
      final provider = await const FlutterAppAuth().authorizeAndExchangeCode(
        AuthorizationTokenRequest(
          widget.clientId,
          'com.sulhapp.fieldservice:/oauth/callback',
          issuer: widget.issuer.toString(),
          scopes: const ['openid', 'profile', 'email'],
          promptValues: const ['login'],
        ),
      );
      final token = provider.accessToken;
      if (token == null || token.isEmpty) throw const ApiFailure(401);
      final api = await widget.exchangeSession(widget.origin, token);
      if (mounted) {
        setState(() => _api = api);
        _openPendingOrder();
        api.onSessionExpired = () => _expire(api);
        _expiration = Timer(
          api.expiresAt!.difference(DateTime.now()),
          () => _expire(api),
        );
      } else {
        await api.signOut();
      }
    } catch (_) {
      if (mounted) {
        setState(() => _message = 'تعذر تسجيل الدخول. أعد المحاولة.');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _logout() async {
    final api = _api;
    _discardWorkspace(message: null, signingOut: true);
    try {
      await api?.signOut();
    } catch (_) {
      if (mounted) {
        setState(() => _message = 'تعذر تأكيد إغلاق الجلسة لدى الخادم.');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _links.setMethodCallHandler(null);
    _expiration?.cancel();
    _api?.close();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = _api;
    if (api != null) return AccountHome(api: api, onSignOut: _logout);
    return Scaffold(
      appBar: AppBar(title: const Text('الخدمات الميدانية')),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (_message != null)
                Semantics(liveRegion: true, child: Text(_message!)),
              FilledButton(
                onPressed: _busy ? null : _login,
                child: const Text('تسجيل الدخول'),
              ),
              if (_busy)
                const CircularProgressIndicator(
                  semanticsLabel: 'جارٍ الاتصال بالخادم',
                ),
            ],
          ),
        ),
      ),
    );
  }
}

typedef _Record = Map<String, dynamic>;

class AccountHome extends StatelessWidget {
  const AccountHome({required this.api, required this.onSignOut, super.key});

  final SulhApi api;
  final VoidCallback onSignOut;

  void _open(BuildContext context, String title, Widget body) {
    Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: Text(title)),
          body: body,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: const Text('اختيار واجهة الحساب'),
      actions: [
        Builder(
          builder: (context) => IconButton(
            tooltip: 'إشعارات الطلبات',
            icon: const Icon(Icons.notifications_outlined),
            onPressed: () => Navigator.of(context).push<void>(
              MaterialPageRoute(builder: (_) => OrderInbox(api: api)),
            ),
          ),
        ),
        IconButton(
          tooltip: 'تسجيل الخروج',
          onPressed: onSignOut,
          icon: const Icon(Icons.logout),
        ),
      ],
    ),
    body: _LoadPanel(
      load: api.memberships,
      onExpired: onSignOut,
      children: (context, memberships) {
        final organizations = <String, List<_Record>>{};
        for (final row in memberships) {
          if (const {
            'owner',
            'operations',
            'finance',
          }.contains(row['role_key'])) {
            (organizations[row['organization_id'] as String] ??= []).add(row);
          }
        }

        return [
          ListTile(
            leading: const Icon(Icons.person_outline),
            title: const Text('العميل'),
            onTap: () => _open(
              context,
              'طلبات العميل',
              _LoadPanel(
                load: api.orders,
                children: (_, orders) => _orderTiles(api, orders),
              ),
            ),
          ),
          ListTile(
            leading: const Icon(Icons.handyman_outlined),
            title: const Text('الفني'),
            onTap: () => _open(
              context,
              'حساب الفني',
              _LoadPanel(
                load: () async => (
                  id: await api.accountId(),
                  status: await api.technicianStatus(),
                  offers: await api.technicianOffers(),
                  orders: await api.assignedOrders(),
                ),
                children: (context, profile) => [
                  _TechnicianDocuments(
                    api: api,
                    id: profile.id,
                    status: profile.status,
                  ),
                  if (profile.status != null)
                    Text(
                      profile.status == 'approved'
                          ? 'ملف الفني معتمد'
                          : 'ملف الفني قيد المراجعة',
                    ),
                  const ListTile(title: Text('العروض المسندة')),
                  if (profile.offers.isEmpty)
                    const ListTile(title: Text('لا توجد عروض متاحة.')),
                  for (final offer in profile.offers)
                    ListTile(
                      title: Text(offer['district_code'] as String),
                      subtitle: Text(offer['scheduled_at'] as String),
                    ),
                  const ListTile(title: Text('الطلبات المسندة')),
                  ..._orderTiles(api, profile.orders, technician: true),
                ],
              ),
            ),
          ),
          if (organizations.isNotEmpty)
            ListTile(
              leading: const Icon(Icons.business_outlined),
              title: const Text('المؤسسة'),
              onTap: () => _open(
                context,
                'حساب المؤسسة',
                _OrganizationWorkspace(api: api, organizations: organizations),
              ),
            ),
          _ReviewEntry(api: api, open: _open),
        ];
      },
    ),
  );
}

List<Widget> _orderTiles(
  SulhApi api,
  List<_Record> orders, {
  bool technician = false,
}) => [
  if (orders.isEmpty) const ListTile(title: Text('لا توجد طلبات.')),
  for (final order in orders) ...[
    if (technician && const {'assigned', 'en_route'}.contains(order['status']))
      Builder(
        builder: (context) => ListTile(
          leading: const Icon(Icons.location_on_outlined),
          title: Text(
            'موقع الزيارة ${(order['reference'] as String).split('-').first}',
          ),
          onTap: () => Navigator.push<void>(
            context,
            MaterialPageRoute(
              builder: (_) =>
                  TripLocation(api: api, order: order['id'] as String),
            ),
          ),
        ),
      ),
    Builder(
      builder: (context) => ListTile(
        title: Text('الطلب ${(order['reference'] as String).split('-').first}'),
        leading: const Icon(Icons.assignment_outlined),
        trailing: const Icon(Icons.chevron_right),
        subtitle: Text(orderStatusLabel(order['status'] as String?)),
        onTap: () => Navigator.push<void>(
          context,
          MaterialPageRoute(
            builder: (_) => LinkedOrder(api: api, id: order['id'] as String),
          ),
        ),
      ),
    ),
  ],
];

class _OrganizationWorkspace extends StatefulWidget {
  const _OrganizationWorkspace({
    required this.api,
    required this.organizations,
  });

  final SulhApi api;
  final Map<String, List<_Record>> organizations;

  @override
  State<_OrganizationWorkspace> createState() => _OrganizationWorkspaceState();
}

class _OrganizationWorkspaceState extends State<_OrganizationWorkspace> {
  late String _organization = widget.organizations.keys.first;

  @override
  Widget build(BuildContext context) {
    final organization = _organization;

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(20),
          child: DropdownButtonFormField<String>(
            initialValue: organization,
            decoration: const InputDecoration(labelText: 'المؤسسة'),
            items: [
              for (final entry in widget.organizations.entries)
                DropdownMenuItem(
                  value: entry.key,
                  child: Text(entry.value.first['display_name'] as String),
                ),
            ],
            onChanged: (selected) {
              if (selected != null && selected != _organization) {
                imageCache.clear();
                imageCache.clearLiveImages();
                setState(() => _organization = selected);
              }
            },
          ),
        ),
        Expanded(
          child: _LoadPanel(
            key: ValueKey(organization),
            load: () async {
              final records = await widget.api.memberships();
              final memberships = records
                  .where((row) => row['organization_id'] == organization)
                  .toList();
              final activeRoles = memberships
                  .map((row) => row['role_key'])
                  .toSet();
              final canOperate =
                  activeRoles.contains('owner') ||
                  activeRoles.contains('operations');
              final canFinance =
                  activeRoles.contains('owner') ||
                  activeRoles.contains('finance');
              if (!canOperate && !canFinance) throw const ApiFailure(404);
              return (
                canOperate: canOperate,
                canFinance: canFinance,
                identity: memberships.first,
                settings: canOperate
                    ? await widget.api.organizationSettings(organization)
                    : null,
                orders: canOperate
                    ? await widget.api.orders(organization: organization)
                    : <_Record>[],
                payments: canFinance
                    ? await widget.api.organizationFinance(organization)
                    : <_Record>[],
              );
            },
            children: (context, data) {
              final identity =
                  data.settings?['identity'] as _Record? ?? data.identity;
              final services =
                  data.settings?['services'] as List<dynamic>? ?? const [];
              final logo = Uri.tryParse(identity['logo_url'] as String? ?? '');
              final name = identity['display_name'] as String;
              return [
                ListTile(
                  title: Text(name),
                  leading:
                      logo != null &&
                          logo.scheme == 'https' &&
                          logo.hasAuthority &&
                          logo.userInfo.isEmpty
                      ? Image.network(
                          logo.toString(),
                          width: 44,
                          height: 44,
                          fit: BoxFit.contain,
                          semanticLabel: 'شعار $name',
                          errorBuilder: (_, _, _) =>
                              const Icon(Icons.business_outlined),
                        )
                      : const Icon(Icons.business_outlined),
                ),
                if (data.canOperate) ...[
                  const ListTile(title: Text('كتالوج الخدمات')),
                  if (!services.any((row) => row['active'] == true))
                    const ListTile(title: Text('لا توجد خدمات نشطة.')),
                  for (final service in services.where(
                    (row) => row['active'] == true,
                  ))
                    ListTile(title: Text(service['label_ar'] as String)),
                  const ListTile(title: Text('طلبات المؤسسة')),
                  ..._orderTiles(widget.api, data.orders),
                ],
                if (data.canFinance) ...[
                  const ListTile(title: Text('الحركات المالية')),
                  if (data.payments.isEmpty)
                    const ListTile(title: Text('لا توجد حركات مالية.')),
                  for (final entry in data.payments)
                    ListTile(
                      title: Text(
                        NumberFormat.simpleCurrency(
                          locale: 'ar_SA',
                          name: entry['currency'] as String,
                        ).format((entry['amount_minor'] as int) / 100),
                      ),
                      subtitle: Text(entry['environment'] as String),
                    ),
                ],
              ];
            },
          ),
        ),
      ],
    );
  }
}

class _LoadPanel<T> extends StatefulWidget {
  const _LoadPanel({
    required this.load,
    required this.children,
    this.onExpired,
    super.key,
  });

  final Future<T> Function() load;
  final List<Widget> Function(BuildContext, T) children;
  final VoidCallback? onExpired;

  @override
  State<_LoadPanel<T>> createState() => _LoadPanelState<T>();
}

class _LoadPanelState<T> extends State<_LoadPanel<T>> {
  late Future<T> _data = widget.load();

  Future<void> _refresh() async {
    final refreshed = widget.load();
    setState(() {
      _data = refreshed;
    });
    try {
      await refreshed;
    } catch (_) {
      // The future builder displays the request error.
    }
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<T>(
    future: _data,
    builder: (context, snapshot) {
      if (snapshot.connectionState != ConnectionState.done) {
        return const Center(
          child: CircularProgressIndicator(semanticsLabel: 'جارٍ التحميل'),
        );
      }
      if (snapshot.hasError) {
        final error = snapshot.error;
        final expired =
            error is ApiFailure &&
            error.status == 401 &&
            widget.onExpired != null;
        return Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(error is ApiFailure ? error.message : 'تعذر تحميل الحساب.'),
              TextButton(
                onPressed: expired ? widget.onExpired : _refresh,
                child: Text(
                  expired ? 'العودة لتسجيل الدخول' : 'إعادة المحاولة',
                ),
              ),
            ],
          ),
        );
      }
      return RefreshIndicator(
        onRefresh: _refresh,
        child: ListView(
          padding: const EdgeInsets.all(20),
          physics: const AlwaysScrollableScrollPhysics(),
          children: widget.children(context, snapshot.requireData),
        ),
      );
    },
  );
}

class _TechnicianDocuments extends StatefulWidget {
  const _TechnicianDocuments({
    required this.api,
    required this.id,
    required this.status,
  });

  final SulhApi api;
  final String id;
  final String? status;

  @override
  State<_TechnicianDocuments> createState() => _TechnicianDocumentsState();
}

class _TechnicianDocumentsState extends State<_TechnicianDocuments> {
  bool _opening = false;
  bool _created = false;
  String? _error;

  Future<void> _open() async {
    setState(() {
      _opening = true;
      _error = null;
    });
    try {
      if (widget.status == null && !_created) {
        await widget.api.openTechnicianProfile();
        if (!mounted) return;
        setState(() => _created = true);
      }
      if (!mounted) return;
      await Navigator.push<void>(
        context,
        MaterialPageRoute(
          builder: (_) => MediaScreen(api: widget.api, technician: widget.id),
        ),
      );
    } catch (error) {
      if (mounted) {
        setState(
          () =>
              _error = error is ApiFailure ? error.message : 'تعذر فتح الملف.',
        );
      }
    } finally {
      if (mounted) setState(() => _opening = false);
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      OutlinedButton(
        onPressed: _opening ? null : _open,
        child: Text(
          widget.status == null && !_created
              ? 'فتح ملف فني'
              : 'وثائق التحقق الخاصة بي',
        ),
      ),
      if (_error != null) Semantics(liveRegion: true, child: Text(_error!)),
    ],
  );
}

class _ReviewEntry extends StatefulWidget {
  const _ReviewEntry({required this.api, required this.open});

  final SulhApi api;
  final void Function(BuildContext, String, Widget) open;

  @override
  State<_ReviewEntry> createState() => _ReviewEntryState();
}

class _ReviewEntryState extends State<_ReviewEntry> {
  late final Future<bool> _allowed = _canReview();

  Future<bool> _canReview() async {
    try {
      await widget.api.reviewQueue();
      return true;
    } on ApiFailure catch (error) {
      if (error.status == 403) return false;
      rethrow;
    }
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<bool>(
    future: _allowed,
    builder: (context, snapshot) => !snapshot.hasData || !snapshot.requireData
        ? const SizedBox.shrink()
        : ListTile(
            title: const Text('مراجعة وثائق الفنيين'),
            onTap: () => widget.open(
              context,
              'وثائق تنتظر المراجعة',
              _LoadPanel(
                load: widget.api.reviewQueue,
                children: (_, reviews) => [
                  if (reviews.isEmpty)
                    const ListTile(
                      title: Text('لا توجد وثائق تنتظر المراجعة.'),
                    ),
                  for (final review in reviews)
                    _ReviewTile(api: widget.api, review: review),
                ],
              ),
            ),
          ),
  );
}

class _ReviewTile extends StatefulWidget {
  const _ReviewTile({required this.api, required this.review});

  final SulhApi api;
  final _Record review;

  @override
  State<_ReviewTile> createState() => _ReviewTileState();
}

class _ReviewTileState extends State<_ReviewTile> {
  bool _approved = false;

  @override
  Widget build(BuildContext context) => _approved
      ? const SizedBox.shrink()
      : ListTile(
          title: Text(widget.review['display_name'] as String),
          onTap: () async {
            final approved = await Navigator.push<bool>(
              context,
              MaterialPageRoute(
                builder: (_) => MediaScreen(
                  api: widget.api,
                  technician: widget.review['user_id'] as String,
                  canUpload: false,
                  approve: true,
                ),
              ),
            );
            if (mounted && approved == true) setState(() => _approved = true);
          },
        );
}
