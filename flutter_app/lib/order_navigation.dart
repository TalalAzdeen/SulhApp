import 'package:material_ui/material_ui.dart';

import 'media_screen.dart';
import 'sulh_api.dart';

final _orderId = RegExp(
  r'^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$',
  caseSensitive: false,
);

String? orderIdFromLink(String? link) {
  final uri = link == null ? null : Uri.tryParse(link);
  if (uri == null ||
      uri.scheme != 'sulhapp' ||
      uri.host != 'orders' ||
      uri.hasPort ||
      uri.userInfo.isNotEmpty ||
      uri.hasQuery ||
      uri.hasFragment ||
      !uri.path.startsWith('/')) {
    return null;
  }
  final id = uri.path.substring(1);
  return _orderId.hasMatch(id) ? id.toLowerCase() : null;
}

String orderStatusLabel(String? status) => switch (status) {
  'requested' => 'بانتظار الإسناد',
  'assigned' => 'تم الإسناد',
  'en_route' => 'في الطريق',
  'arrived' => 'وصل الفني',
  'in_progress' => 'قيد التنفيذ',
  'completed' => 'مكتمل',
  'cancelled' => 'ملغى',
  _ => 'حالة غير متاحة',
};

class LinkedOrder extends StatefulWidget {
  const LinkedOrder({
    required this.api,
    required this.id,
    this.onOpen,
    super.key,
  });

  final SulhApi api;
  final String id;
  final Future<void> Function()? onOpen;

  @override
  State<LinkedOrder> createState() => _LinkedOrderState();
}

class _LinkedOrderState extends State<LinkedOrder> {
  late Future<Map<String, dynamic>> _order = _load();

  Future<Map<String, dynamic>> _load() async {
    final order = await widget.api.order(widget.id);
    if (!mounted) return order;
    // A failed acknowledgement leaves the notification available to retry.
    widget.onOpen?.call().ignore();
    return order;
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('تفاصيل الطلب')),
    body: FutureBuilder(
      future: _order,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        if (!snapshot.hasData) {
          final error = snapshot.error;
          final unavailable =
              error is ApiFailure && const {403, 404}.contains(error.status);
          return Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  unavailable
                      ? 'الطلب غير متاح لهذا الحساب.'
                      : 'تعذر تحميل الطلب.',
                ),
                if (!unavailable)
                  TextButton(
                    onPressed: () => setState(() {
                      _order = _load();
                    }),
                    child: const Text('إعادة المحاولة'),
                  ),
              ],
            ),
          );
        }
        final order = snapshot.requireData;
        final status = order['status'] as String?;
        return ListView(
          padding: const EdgeInsets.all(20),
          children: [
            ListTile(
              title: Text('الطلب ${order['reference']}'),
              subtitle: Text(orderStatusLabel(status)),
            ),
            OutlinedButton(
              onPressed: () => Navigator.of(context).push<void>(
                MaterialPageRoute(
                  builder: (_) => MediaScreen(
                    api: widget.api,
                    order: widget.id,
                    canUpload: !const {
                      'completed',
                      'cancelled',
                    }.contains(status),
                  ),
                ),
              ),
              child: const Text('صور الطلب'),
            ),
          ],
        );
      },
    ),
  );
}

class OrderInbox extends StatefulWidget {
  const OrderInbox({required this.api, super.key});

  final SulhApi api;

  @override
  State<OrderInbox> createState() => _OrderInboxState();
}

class _OrderInboxState extends State<OrderInbox> {
  late Future<List<Map<String, dynamic>>> _notifications = widget.api
      .orderNotifications();

  void _refresh() {
    setState(() {
      _notifications = widget.api.orderNotifications();
    });
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: const Text('إشعارات الطلبات'),
      actions: [
        IconButton(
          tooltip: 'تحديث الإشعارات',
          onPressed: _refresh,
          icon: const Icon(Icons.refresh),
        ),
      ],
    ),
    body: FutureBuilder(
      future: _notifications,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        if (!snapshot.hasData) {
          return Center(
            child: TextButton(
              onPressed: _refresh,
              child: const Text('تعذر تحميل الإشعارات. أعد المحاولة'),
            ),
          );
        }
        final items = snapshot.requireData;
        if (items.isEmpty) {
          return const Center(child: Text('لا توجد إشعارات جديدة.'));
        }
        return ListView(
          children: [
            for (final item in items)
              ListTile(
                leading: const Icon(Icons.notifications_outlined),
                title: Text(
                  item['event_type'] == 'payment.confirmed'
                      ? 'تأكيد الدفع'
                      : orderStatusLabel(item['order_state'] as String?),
                ),
                onTap: () async {
                  final id = item['order_id'] as String;
                  if (!_orderId.hasMatch(id)) return;
                  await Navigator.of(context).push<void>(
                    MaterialPageRoute(
                      builder: (_) => LinkedOrder(
                        api: widget.api,
                        id: id,
                        onOpen: () => widget.api.acknowledgeNotification(
                          item['id'] as int,
                        ),
                      ),
                    ),
                  );
                  if (mounted) _refresh();
                },
              ),
          ],
        );
      },
    ),
  );
}
