import 'package:flutter/foundation.dart';
import 'package:flutter_appauth/flutter_appauth.dart';
import 'package:material_ui/material_ui.dart';

import 'media_screen.dart';
import 'sulh_api.dart';

class ConnectedWorkspace extends StatefulWidget {
  const ConnectedWorkspace({
    required this.origin,
    required this.issuer,
    required this.clientId,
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

  @override
  State<ConnectedWorkspace> createState() => _ConnectedWorkspaceState();
}

class _ConnectedWorkspaceState extends State<ConnectedWorkspace> {
  SulhApi? _api;
  bool _busy = false;
  String? _message;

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
        ),
      );
      final token = provider.accessToken;
      if (token == null || token.isEmpty) throw const ApiFailure(401);
      final api = await SulhApi.exchange(widget.origin, token);
      if (mounted) {
        setState(() => _api = api);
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
    setState(() {
      _api = null;
      _busy = true;
      _message = null;
    });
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
    _api?.close();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = _api;
    if (api != null) return _AccountHome(api: api, onSignOut: _logout);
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

typedef _Account = ({
  String id,
  String? status,
  List<Map<String, dynamic>> orders,
  List<Map<String, dynamic>> reviews,
});

class _AccountHome extends StatefulWidget {
  const _AccountHome({required this.api, required this.onSignOut});

  final SulhApi api;
  final VoidCallback onSignOut;

  @override
  State<_AccountHome> createState() => _AccountHomeState();
}

class _AccountHomeState extends State<_AccountHome> {
  late Future<_Account> _account;
  bool _openingProfile = false;
  String? _message;

  @override
  void initState() {
    super.initState();
    _account = _load();
  }

  Future<_Account> _load() async {
    final id = await widget.api.accountId();
    final status = await widget.api.technicianStatus();
    final orders = await widget.api.orders();
    List<Map<String, dynamic>> reviews = [];
    try {
      reviews = await widget.api.reviewQueue();
    } on ApiFailure catch (error) {
      if (error.status != 403) rethrow;
    }
    return (id: id, status: status, orders: orders, reviews: reviews);
  }

  void _refresh() => setState(() => _account = _load());

  Future<void> _openProfile(String account, String? status) async {
    if (_openingProfile) return;
    setState(() {
      _openingProfile = true;
      _message = null;
    });
    try {
      if (status == null) await widget.api.openTechnicianProfile();
      if (!mounted) return;
      await Navigator.push<void>(
        context,
        MaterialPageRoute(
          builder: (context) =>
              MediaScreen(api: widget.api, technician: account),
        ),
      );
      if (mounted) _refresh();
    } catch (error) {
      if (mounted) {
        setState(
          () => _message = error is ApiFailure
              ? error.message
              : 'تعذر فتح الملف.',
        );
      }
    } finally {
      if (mounted) setState(() => _openingProfile = false);
    }
  }

  Future<void> _openReview(String technician) async {
    final approved = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (context) => MediaScreen(
          api: widget.api,
          technician: technician,
          canUpload: false,
          approve: true,
        ),
      ),
    );
    if (mounted && approved == true) _refresh();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: const Text('الخدمات الميدانية'),
      actions: [
        IconButton(
          tooltip: 'تسجيل الخروج',
          onPressed: widget.onSignOut,
          icon: const Icon(Icons.logout),
        ),
      ],
    ),
    body: FutureBuilder<_Account>(
      future: _account,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(
            child: CircularProgressIndicator(semanticsLabel: 'تحميل الحساب'),
          );
        }
        if (snapshot.hasError) {
          final error = snapshot.error;
          return Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  error is ApiFailure ? error.message : 'تعذر تحميل الحساب.',
                ),
                if (error is ApiFailure && error.status == 401)
                  TextButton(
                    onPressed: widget.onSignOut,
                    child: const Text('العودة لتسجيل الدخول'),
                  )
                else
                  TextButton(
                    onPressed: _refresh,
                    child: const Text('إعادة المحاولة'),
                  ),
              ],
            ),
          );
        }
        final account = snapshot.data!;
        return RefreshIndicator(
          onRefresh: () async {
            _refresh();
            try {
              await _account;
            } catch (_) {
              // The future builder displays the request error.
            }
          },
          child: ListView(
            padding: const EdgeInsets.all(20),
            physics: const AlwaysScrollableScrollPhysics(),
            children: [
              if (_message != null)
                Semantics(liveRegion: true, child: Text(_message!)),
              OutlinedButton(
                onPressed: _openingProfile
                    ? null
                    : () => _openProfile(account.id, account.status),
                child: Text(
                  account.status == null
                      ? 'فتح ملف فني'
                      : 'وثائق التحقق الخاصة بي',
                ),
              ),
              if (account.status != null)
                Text(
                  account.status == 'approved'
                      ? 'ملف الفني معتمد'
                      : 'ملف الفني قيد المراجعة',
                ),
              const SizedBox(height: 20),
              Text('الطلبات', style: Theme.of(context).textTheme.titleLarge),
              if (account.orders.isEmpty)
                const ListTile(title: Text('لا توجد طلبات.')),
              for (final order in account.orders)
                ListTile(
                  title: Text(
                    'الطلب ${(order['reference'] as String).split('-').first}',
                  ),
                  leading: const Icon(Icons.assignment_outlined),
                  trailing: const Icon(Icons.image_outlined),
                  subtitle: const Text('صور الطلب'),
                  onTap: () => Navigator.push<void>(
                    context,
                    MaterialPageRoute(
                      builder: (context) => MediaScreen(
                        api: widget.api,
                        order: order['id'] as String,
                        canUpload: !{
                          'completed',
                          'cancelled',
                        }.contains(order['status']),
                      ),
                    ),
                  ),
                ),
              if (account.reviews.isNotEmpty) ...[
                const SizedBox(height: 20),
                Text(
                  'وثائق تنتظر المراجعة',
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                for (final review in account.reviews)
                  ListTile(
                    title: Text(review['display_name'] as String),
                    onTap: () => _openReview(review['user_id'] as String),
                  ),
              ],
            ],
          ),
        );
      },
    ),
  );
}
