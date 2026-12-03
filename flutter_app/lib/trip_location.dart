import 'dart:async';

import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import 'sulh_api.dart';

class TripLocation extends StatefulWidget {
  const TripLocation({
    required this.api,
    required this.order,
    this.channel = const MethodChannel('sulh/location'),
    super.key,
  });

  final SulhApi api;
  final String order;
  final MethodChannel channel;

  @override
  State<TripLocation> createState() => _TripLocationState();
}

class _TripLocationState extends State<TripLocation>
    with WidgetsBindingObserver {
  Future<Map<String, dynamic>>? _order;
  Timer? _next;
  String? _session;
  String? _notice;
  String? _accuracy;
  DateTime? _started;
  bool _sharing = false;
  bool _busy = false;
  bool _stopped = false;
  bool _visible = true;
  int _sequence = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _reload();
  }

  void _reload() => _order = widget.api.order(widget.order);

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _visible = true;
    if (state == AppLifecycleState.hidden ||
        state == AppLifecycleState.paused) {
      _visible = false;
      if (_sharing) unawaited(_stop());
    }
  }

  Future<void> _depart(int version) async {
    setState(() {
      _busy = true;
      _notice = null;
    });
    try {
      await widget.api.transitionOrder(widget.order, 'en_route', version);
    } catch (_) {
      if (mounted) _notice = 'تعذر تسجيل الانطلاق. تحقّق من حالة الطلب.';
    } finally {
      if (mounted) {
        setState(() {
          _reload();
          _busy = false;
        });
      }
    }
  }

  Future<void> _start() async {
    setState(() {
      _busy = true;
      _notice = null;
    });
    try {
      final status = await widget.channel.invokeMapMethod<String, dynamic>(
        'request',
      );
      if (!mounted || !_visible) return;
      if (status?['accuracy'] == 'denied') {
        _notice = 'لم يُمنح إذن الموقع. يمكنك منحه من إعدادات التطبيق.';
        return;
      }
      if (status?['enabled'] != true) {
        _notice = 'خدمة الموقع متوقفة. فعّلها من إعدادات الهاتف.';
        return;
      }
      final active = await widget.api.activeTracking(widget.order);
      if (!mounted || !_visible) return;
      _session = active['session_id'] as String;
      _sequence = active['last_sequence'] as int? ?? 0;
      setState(() {
        _accuracy = status!['accuracy'] as String;
        _sharing = true;
      });
      unawaited(_publish(_session!));
    } on ApiFailure catch (failure) {
      if (mounted) _notice = failure.message;
    } catch (_) {
      if (mounted) _notice = 'تعذر فحص إذن الموقع.';
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  bool _current(String session) => mounted && _sharing && _session == session;

  Future<void> _publish(String session) async {
    try {
      final fix = await widget.channel.invokeMapMethod<String, dynamic>(
        'position',
      );
      if (!_current(session)) return;
      final captured = DateTime.fromMillisecondsSinceEpoch(
        fix!['timestamp'] as int,
        isUtc: true,
      );
      await widget.api.publishLocation(widget.order, session, {
        'sequence': ++_sequence,
        'captured_at': captured.toIso8601String(),
        'latitude': fix['latitude'] as num,
        'longitude': fix['longitude'] as num,
        'accuracy_meters': fix['accuracy'] as num,
      });
      if (_current(session)) {
        setState(() {
          _started ??= DateTime.now();
          _notice = null;
        });
      }
    } on ApiFailure catch (failure) {
      if (!_current(session)) return;
      if (const {401, 403, 404, 409}.contains(failure.status)) {
        await _stop();
        if (mounted) {
          setState(() => _notice = 'توقفت المشاركة لأن جلسة الرحلة تغيّرت.');
        }
        return;
      }
      setState(() => _notice = 'تعذر إرسال الموقع. ستجري إعادة المحاولة.');
    } on PlatformException catch (failure) {
      if (!_current(session)) return;
      if (const {'denied', 'disabled'}.contains(failure.code)) {
        await _stop();
        if (mounted) {
          setState(() => _notice = 'توقفت المشاركة بسبب إعدادات الموقع.');
        }
        return;
      }
      setState(() => _notice = 'لم تصل نقطة موقع بعد. ستجري إعادة المحاولة.');
    } catch (_) {
      if (_current(session)) {
        setState(() => _notice = 'تعذر إرسال الموقع. ستجري إعادة المحاولة.');
      }
    }
    if (_current(session)) {
      _next = Timer(
        const Duration(seconds: 10),
        () => unawaited(_publish(session)),
      );
    }
  }

  Future<void> _stop() async {
    final session = _session;
    if (session == null || _busy) return;
    _next?.cancel();
    setState(() {
      _sharing = false;
      _busy = true;
    });
    widget.channel.invokeMethod<void>('cancel').ignore();
    try {
      await _closeSession(session);
      _session = null;
      _stopped = true;
      _notice = 'أوقفت مشاركة الموقع لهذه الرحلة.';
    } catch (_) {
      _notice = 'توقف الإرسال من الهاتف. أعد محاولة إغلاق المشاركة لدى الخادم.';
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _closeSession(String session) async {
    try {
      await widget.api.stopTracking(widget.order, session);
    } on ApiFailure catch (failure) {
      if (!const {401, 403, 404, 409}.contains(failure.status)) rethrow;
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _next?.cancel();
    if (_sharing) widget.channel.invokeMethod<void>('cancel').ignore();
    final session = _session;
    if (session != null) _closeSession(session).ignore();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('مشاركة موقع الزيارة')),
    body: FutureBuilder(
      future: _order,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        if (!snapshot.hasData) {
          return Center(
            child: OutlinedButton(
              onPressed: () => setState(_reload),
              child: const Text('تعذر فتح الطلب. أعد المحاولة'),
            ),
          );
        }
        final order = snapshot.requireData;
        return ListView(
          padding: const EdgeInsets.all(20),
          children: [
            const Text(
              'يسمح الإذن لعميل الطلب وفريق المؤسسة المخوّل بمتابعة موقعك أثناء توجّهك للزيارة.',
            ),
            if (_accuracy == 'approximate')
              const ListTile(title: Text('دقة الموقع تقريبية')),
            if (_sharing)
              Semantics(
                liveRegion: true,
                child: Text(
                  _started == null
                      ? 'بانتظار إرسال أول نقطة موقع'
                      : 'بدأت المشاركة الساعة ${MaterialLocalizations.of(context).formatTimeOfDay(TimeOfDay.fromDateTime(_started!))}',
                ),
              ),
            if (_notice != null)
              Semantics(liveRegion: true, child: Text(_notice!)),
            if (_session != null)
              FilledButton(
                onPressed: _busy ? null : _stop,
                child: Text(
                  _sharing ? 'إيقاف مشاركة الموقع' : 'إعادة محاولة الإيقاف',
                ),
              )
            else if (order['status'] == 'assigned')
              FilledButton(
                onPressed: _busy
                    ? null
                    : () => _depart(order['version'] as int),
                child: const Text('تسجيل الانطلاق'),
              )
            else if (order['status'] == 'en_route' && !_stopped)
              FilledButton(
                onPressed: _busy ? null : _start,
                child: const Text('السماح بمشاركة الموقع'),
              )
            else if (!_stopped)
              const Text('تتاح المشاركة خلال الرحلة إلى الزيارة.'),
          ],
        );
      },
    ),
  );
}
