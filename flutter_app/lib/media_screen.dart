import 'dart:typed_data';

import 'package:file_selector/file_selector.dart';
import 'package:material_ui/material_ui.dart';

import 'sulh_api.dart';

Future<XFile?> pickServiceImage() => openFile(
  acceptedTypeGroups: const [
    XTypeGroup(
      label: 'JPEG أو PNG',
      extensions: ['jpg', 'jpeg', 'png'],
      mimeTypes: ['image/jpeg', 'image/png'],
    ),
  ],
);

class MediaScreen extends StatefulWidget {
  const MediaScreen({
    required this.api,
    this.order,
    this.technician,
    this.canUpload = true,
    this.approve = false,
    this.pick = pickServiceImage,
    super.key,
  }) : assert((order == null) != (technician == null));

  final SulhApi api;
  final String? order;
  final String? technician;
  final bool canUpload;
  final bool approve;
  final Future<XFile?> Function() pick;

  @override
  State<MediaScreen> createState() => _MediaScreenState();
}

class _MediaScreenState extends State<MediaScreen> {
  late Future<List<Map<String, dynamic>>> _files;
  String _phase = 'before';
  String? _message;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _files = _load();
  }

  Future<List<Map<String, dynamic>>> _load() => widget.api.attachments(
    order: widget.order,
    technician: widget.technician,
  );

  String _error(Object? error) =>
      error is ApiFailure ? error.message : 'تعذر تنفيذ الإجراء. أعد المحاولة.';

  Future<void> _act(Future<void> Function() action) async {
    if (_busy) return;
    setState(() {
      _busy = true;
      _message = null;
    });
    try {
      await action();
    } catch (error) {
      if (mounted) setState(() => _message = _error(error));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _upload() => _act(() async {
    final file = await widget.pick();
    if (file == null || !mounted) return;
    final extension = file.name.split('.').last.toLowerCase();
    final mime = switch (extension) {
      'jpg' || 'jpeg' => 'image/jpeg',
      'png' => 'image/png',
      _ => throw const ApiFailure(415),
    };
    if (await file.length() > 1048576) throw const ApiFailure(413);
    final content = await file.readAsBytes();
    if (content.length > 1048576) throw const ApiFailure(413);
    if (!mounted) return;
    await widget.api.upload(content, mime, order: widget.order, phase: _phase);
    if (mounted) {
      setState(() {
        _files = _load();
        _message = 'تم رفع الصورة.';
      });
    }
  });

  Future<void> _view(String id) async {
    Uint8List? image;
    await _act(() async {
      image = await widget.api.download(id);
    });
    if (!mounted || image == null) return;
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('معاينة الصورة'),
        content: Image.memory(
          image!,
          semanticLabel: 'صورة المرفق',
          errorBuilder: (context, error, stack) =>
              const Text('تعذر عرض الصورة.'),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('إغلاق'),
          ),
        ],
      ),
    );
  }

  Future<bool> _confirm(String title, String action) async =>
      await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(title),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('إلغاء'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: Text(action),
            ),
          ],
        ),
      ) ??
      false;

  Future<void> _remove(String id) async {
    if (!await _confirm('حذف الصورة؟', 'حذف')) return;
    if (!mounted) return;
    await _act(() async {
      await widget.api.remove(id);
      if (mounted) {
        setState(() {
          _files = _load();
          _message = 'حُذفت الصورة.';
        });
      }
    });
  }

  Future<void> _approve() async {
    if (!await _confirm('هل تريد اعتماد الفني بعد مراجعة الوثائق؟', 'اعتماد')) {
      return;
    }
    if (!mounted) return;
    await _act(() async {
      await widget.api.approveTechnician(widget.technician!);
      if (mounted) Navigator.pop(context, true);
    });
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: Text(widget.order == null ? 'وثائق التحقق' : 'صور الطلب'),
    ),
    body: ListView(
      padding: const EdgeInsets.all(20),
      children: [
        if (widget.canUpload) ...[
          if (widget.order != null)
            DropdownButtonFormField<String>(
              initialValue: _phase,
              decoration: const InputDecoration(labelText: 'مرحلة العمل'),
              items: const [
                DropdownMenuItem(value: 'before', child: Text('قبل العمل')),
                DropdownMenuItem(value: 'after', child: Text('بعد العمل')),
              ],
              onChanged: _busy
                  ? null
                  : (value) => setState(() => _phase = value!),
            ),
          const SizedBox(height: 12),
          OutlinedButton.icon(
            onPressed: _busy ? null : _upload,
            icon: const Icon(Icons.add_photo_alternate_outlined),
            label: const Text('إرفاق صورة اختياريًا'),
          ),
        ],
        if (_busy) const LinearProgressIndicator(),
        if (_message != null)
          Semantics(liveRegion: true, child: Text(_message!)),
        FutureBuilder<List<Map<String, dynamic>>>(
          future: _files,
          builder: (context, snapshot) {
            if (snapshot.connectionState != ConnectionState.done) {
              return const Center(
                child: CircularProgressIndicator(
                  semanticsLabel: 'تحميل المرفقات',
                ),
              );
            }
            if (snapshot.hasError) {
              return Column(
                children: [
                  Text(_error(snapshot.error)),
                  TextButton(
                    onPressed: () => setState(() => _files = _load()),
                    child: const Text('إعادة المحاولة'),
                  ),
                ],
              );
            }
            final files = snapshot.data!;
            if (files.isEmpty) return const Text('لا توجد مرفقات.');
            return Column(
              children: [
                for (final file in files)
                  ListTile(
                    title: Text(switch (file['phase']) {
                      'before' => 'قبل العمل',
                      'after' => 'بعد العمل',
                      _ => 'وثيقة تحقق',
                    }),
                    subtitle: Text(file['media_type'] as String),
                    leading: const Icon(Icons.image_outlined),
                    onTap: _busy ? null : () => _view(file['id'] as String),
                    trailing: file['can_remove'] == true
                        ? IconButton(
                            tooltip: 'حذف الصورة',
                            onPressed: _busy
                                ? null
                                : () => _remove(file['id'] as String),
                            icon: const Icon(Icons.delete_outline),
                          )
                        : null,
                  ),
                if (widget.approve)
                  FilledButton(
                    onPressed: _busy ? null : _approve,
                    child: const Text('اعتماد الفني'),
                  ),
              ],
            );
          },
        ),
      ],
    ),
  );
}
