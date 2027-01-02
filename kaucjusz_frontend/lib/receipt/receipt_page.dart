import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'package:flutter/services.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:geolocator/geolocator.dart';
import 'package:kaucjusz_go/models/receipt_scan.dart';
import 'package:kaucjusz_go/receipt/widgets/camera_error_view.dart';
import 'package:kaucjusz_go/receipt/widgets/receipt_bottom_sheet.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';

Future<CameraController> initCamera() async {
  final availableCams = await availableCameras();

  if (availableCams.isEmpty) {
    throw Exception("No camera");
  }

  final cam = availableCams
      .where((camera) => camera.lensDirection == CameraLensDirection.back)
      .firstOrNull;

  if (cam == null) throw Exception("No valid back camera found");

  final controller = CameraController(
    cam,
    ResolutionPreset.veryHigh,
    enableAudio: false,
  );
  await controller.initialize();
  await controller.lockCaptureOrientation(DeviceOrientation.portraitUp);
  await controller.setFocusMode(FocusMode.auto);
  return controller;
}

class ReceiptPage extends StatefulWidget {
  const ReceiptPage({super.key});

  @override
  State<ReceiptPage> createState() => _ReceiptPageState();
}

class _ReceiptPageState extends State<ReceiptPage> {
  late Future<CameraController> controllerFuture;
  late AppLifecycleListener _lifecycleListener;
  bool _isScanning = false;

  @override
  void initState() {
    controllerFuture = initCamera();
    _lifecycleListener = AppLifecycleListener(
      onHide: _disposeCamera,
      onShow: _restartCamera,
    );
    super.initState();
  }

  @override
  void dispose() {
    _disposeCamera();
    _lifecycleListener.dispose();
    super.dispose();
  }

  void _disposeCamera() {
    controllerFuture
        .then((c) => c.dispose())
        .catchError((error) => debugPrint(error.toString()));
  }

  void _restartCamera() {
    setState(() {
      controllerFuture = initCamera();
    });
  }

  Future<ReceiptScan> _scanReceipt() async {
    final controller = await controllerFuture;
    final file = await controller.takePicture();

    var scan = await DatabaseService().uploadReceipt(file.path, null);

    while (!scan.status.isFinal) {
      await Future.delayed(Duration(seconds: 1));
      scan = await DatabaseService().getReceiptScan(scan.id);
    }

    return scan;
  }

  Future<void> takePicture() async {
    if (_isScanning) return;
    setState(() => _isScanning = true);
    try {
      final future = _scanReceipt();

      if (!mounted) return;

      await showModalBottomSheet(
        showDragHandle: true,
        context: context,
        builder: (context) => FutureBuilder(
          future: future,
          builder: (context, asyncSnapshot) {
            if (asyncSnapshot.connectionState != .done) {
              return ReceiptBottomSheet(status: .waiting);
            }
            if (asyncSnapshot.hasError) {
              return ReceiptBottomSheet(status: .failure);
            }

            final data = asyncSnapshot.data!;
            return ReceiptBottomSheet(
              status: data.status == .zaakceptowany ? .success : .failure,
              scan: data,
            );
          },
        ),
      );

      await UserService().load();
    } catch (error) {
      debugPrint(error.toString());
    } finally {
      if (mounted) {
        setState(() => _isScanning = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return FutureBuilder(
      future: controllerFuture,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(
            child: CircularProgressIndicator(),
          ); // jeszcze czekamy
        }
        if (snapshot.hasError) {
          return CameraErrorView(
            error: snapshot.error,
            onOpenSettings: Geolocator.openAppSettings,
            onRetry: _restartCamera,
          );
        }
        final controller = snapshot.data!;
        final size = controller.value.previewSize!;
        return AnnotatedRegion<SystemUiOverlayStyle>(
          value: SystemUiOverlayStyle.light,
          child: Stack(
            children: [
              SizedBox.expand(
                child: FittedBox(
                  fit: BoxFit.cover,
                  child: SizedBox(
                    height: size.width,
                    width: size.height,
                    child: CameraPreview(controller),
                  ),
                ),
              ),
              Center(
                child: SvgPicture.asset(
                  "assets/scan.svg",
                  semanticsLabel: 'My SVG Image',
                  colorFilter: ColorFilter.mode(Colors.black, BlendMode.srcIn),
                  height: 200,
                  width: 300,
                ),
              ),
              Align(
                alignment: AlignmentGeometry.bottomCenter,
                child: Padding(
                  padding: const EdgeInsets.only(bottom: 24),
                  child: SizedBox(
                    width: 78,
                    height: 78,
                    child: FloatingActionButton.large(
                      elevation: 1,
                      shape: const CircleBorder(),
                      onPressed: !_isScanning ? takePicture : null,
                      child: Icon(Icons.photo_camera_outlined, size: 36),
                    ),
                  ),
                ),
              ),
            ],
          ),
        );
      },
    );
  }
}
