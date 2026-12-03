import 'dart:convert';
import 'dart:math';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

class ApiFailure implements Exception {
  const ApiFailure(this.status);

  final int status;

  String get message => switch (status) {
    401 => 'انتهت الجلسة. سجّل الدخول من جديد.',
    403 || 404 => 'الملف أو الطلب غير متاح لهذا الحساب.',
    409 => 'تعذر تنفيذ الإجراء في الحالة الحالية.',
    413 => 'حجم الصورة يتجاوز الحد المسموح وهو ١ ميغابايت.',
    415 || 422 => 'اختر صورة صالحة بصيغة JPEG أو PNG.',
    _ => 'تعذر الاتصال بالخادم. أعد المحاولة.',
  };
}

class SulhApi {
  SulhApi(
    this.origin,
    this._sessionToken, {
    http.Client? client,
    this.expiresAt,
  }) : _client = client ?? http.Client();

  final Uri origin;
  final String _sessionToken;
  final http.Client _client;
  final DateTime? expiresAt;
  void Function()? onSessionExpired;

  static Future<SulhApi> exchange(Uri origin, String providerToken) async {
    final client = http.Client();
    try {
      final response = await _send(
        client,
        origin,
        providerToken,
        'POST',
        '/v1/auth/session',
      );
      final data = jsonDecode(response.body) as Map<String, dynamic>;
      return SulhApi(
        origin,
        data['token'] as String,
        client: client,
        expiresAt: DateTime.parse(data['expires_at'] as String),
      );
    } catch (_) {
      client.close();
      rethrow;
    }
  }

  static Future<http.Response> _send(
    http.Client client,
    Uri origin,
    String token,
    String method,
    String path, {
    Uint8List? content,
    String? contentType,
  }) async {
    final relative = Uri.parse(path);
    if (relative.hasScheme ||
        relative.hasAuthority ||
        !path.startsWith('/v1/')) {
      throw const ApiFailure(422);
    }
    final request = http.Request(method, origin.resolveUri(relative))
      ..followRedirects = false
      ..headers['Authorization'] = 'Bearer $token';
    if (content != null) {
      request.bodyBytes = content;
      request.headers['Content-Type'] = contentType!;
    }
    final response = await http.Response.fromStream(
      await client.send(request).timeout(const Duration(seconds: 15)),
    ).timeout(const Duration(seconds: 15));
    if (response.statusCode >= 300) {
      throw ApiFailure(response.statusCode);
    }
    return response;
  }

  Future<http.Response> _request(
    String method,
    String path, {
    Uint8List? content,
    String? contentType,
  }) async {
    try {
      return await _send(
        _client,
        origin,
        _sessionToken,
        method,
        path,
        content: content,
        contentType: contentType,
      );
    } on ApiFailure catch (error) {
      if (error.status == 401) {
        final expired = onSessionExpired;
        onSessionExpired = null;
        expired?.call();
      }
      rethrow;
    }
  }

  Future<Map<String, dynamic>> _object(String method, String path) async =>
      jsonDecode((await _request(method, path)).body) as Map<String, dynamic>;

  Future<List<Map<String, dynamic>>> _list(String path) async =>
      (jsonDecode((await _request('GET', path)).body) as List<dynamic>)
          .cast<Map<String, dynamic>>();

  Future<String> accountId() async =>
      (await _object('GET', '/v1/me'))['id'] as String;

  Future<List<Map<String, dynamic>>> orders({String? organization}) =>
      _orders(organization == null ? 'customer' : 'organization', organization);

  Future<List<Map<String, dynamic>>> assignedOrders() =>
      _orders('technician', null);

  Future<List<Map<String, dynamic>>> _orders(
    String scope,
    String? organization,
  ) async {
    final path = Uri(
      path: '/v1/orders',
      queryParameters: {'scope': scope, 'organization': ?organization},
    );
    return ((await _object('GET', path.toString()))['items'] as List<dynamic>)
        .cast<Map<String, dynamic>>();
  }

  Future<Map<String, dynamic>> order(String id) =>
      _object('GET', '/v1/orders/$id');

  Future<void> transitionOrder(String id, String status, int version) => _json(
    'POST',
    '/v1/orders/$id/transitions',
    {'status': status, 'expected_version': version},
  );

  Future<Map<String, dynamic>> activeTracking(String id) =>
      _object('GET', '/v1/orders/$id/tracking');

  Future<void> publishLocation(
    String id,
    String session,
    Map<String, Object> point,
  ) => _json('POST', '/v1/orders/$id/tracking/$session/points', point);

  Future<void> stopTracking(String id, String session) async {
    await _request('DELETE', '/v1/orders/$id/tracking/$session');
  }

  Future<void> _json(
    String method,
    String path,
    Map<String, Object> body,
  ) async {
    await _request(
      method,
      path,
      content: Uint8List.fromList(utf8.encode(jsonEncode(body))),
      contentType: 'application/json',
    );
  }

  String? _notificationInstallation;
  Future<void>? _notificationRegistration;

  String _newInstallation() {
    final random = Random.secure();
    final bytes = List.generate(16, (_) => random.nextInt(256));
    bytes[6] = (bytes[6] & 0x0f) | 0x40;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    final hex = bytes
        .map((byte) => byte.toRadixString(16).padLeft(2, '0'))
        .join();
    return '${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}';
  }

  Future<List<Map<String, dynamic>>> orderNotifications() async {
    final installation = _notificationInstallation ??= _newInstallation();
    final path = '/v1/notification-devices/$installation';
    final registration = _notificationRegistration ??= _json('PUT', path, {
      'order_events': true,
      'payment_events': true,
    });
    try {
      await registration;
    } catch (_) {
      if (identical(_notificationRegistration, registration)) {
        _notificationRegistration = null;
      }
      rethrow;
    }
    return _list('$path/notifications');
  }

  Future<void> acknowledgeNotification(int id) async {
    final installation = _notificationInstallation;
    if (installation == null) return;
    await _request(
      'POST',
      '/v1/notification-devices/$installation/notifications/$id/ack',
    );
  }

  Future<List<Map<String, dynamic>>> memberships() => _list('/v1/memberships');

  Future<List<Map<String, dynamic>>> technicianOffers() =>
      _list('/v1/technician-offers');

  Future<Map<String, dynamic>> organizationSettings(String organization) =>
      _object('GET', '/v1/organizations/$organization/settings');

  Future<List<Map<String, dynamic>>> organizationFinance(String organization) =>
      _list('/v1/organizations/$organization/finance');

  Future<String?> technicianStatus() async {
    try {
      return (await _object('GET', '/v1/technician-profile'))['state']
          as String;
    } on ApiFailure catch (failure) {
      if (failure.status == 404) return null;
      rethrow;
    }
  }

  Future<String> openTechnicianProfile() async =>
      (await _object('POST', '/v1/technician-profile'))['state'] as String;

  Future<List<Map<String, dynamic>>> reviewQueue() =>
      _list('/v1/review/technicians/pending-documents');

  Future<void> approveTechnician(String technician) async {
    await _request('POST', '/v1/review/technicians/$technician/approve');
  }

  Future<List<Map<String, dynamic>>> attachments({
    String? order,
    String? technician,
  }) => _list(
    order == null
        ? '/v1/technicians/$technician/verification-documents'
        : '/v1/orders/$order/attachments',
  );

  Future<void> upload(
    Uint8List content,
    String contentType, {
    String? order,
    String phase = 'before',
  }) async {
    await _request(
      'POST',
      order == null
          ? '/v1/technician-profile/documents'
          : '/v1/orders/$order/attachments?phase=$phase',
      content: content,
      contentType: contentType,
    );
  }

  Future<Uint8List> download(String id) async {
    final grant = await _object('POST', '/v1/attachments/$id/download-link');
    final path = grant['download_path'] as String;
    final prefix = '/v1/attachments/$id/download/';
    if (!path.startsWith(prefix) ||
        !RegExp(r'^[A-Za-z0-9_-]{43}$')
            .hasMatch(path.substring(prefix.length))) {
      throw const ApiFailure(422);
    }
    return (await _request('GET', path)).bodyBytes;
  }

  Future<void> remove(String id) async {
    await _request('DELETE', '/v1/attachments/$id');
  }

  Future<void> signOut() async {
    try {
      await _request('DELETE', '/v1/auth/session');
    } finally {
      close();
    }
  }

  void close() {
    onSessionExpired = null;
    _client.close();
  }
}
