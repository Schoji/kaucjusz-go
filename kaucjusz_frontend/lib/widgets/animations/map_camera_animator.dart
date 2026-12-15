import 'package:flutter/animation.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';

/// Moves a [MapController]'s camera smoothly instead of jumping.
///
/// Create it once in a State that mixes in a TickerProvider, call
/// [animateTo] instead of `mapController.move`, call [stop] when the user
/// grabs the map, and [dispose] it together with the State.
class MapCameraAnimator {
  MapCameraAnimator({required this.mapController, required TickerProvider vsync})
    : _controller = AnimationController(vsync: vsync) {
    _curve = CurvedAnimation(parent: _controller, curve: Curves.easeInOutCubic);
    _controller.addListener(_tick);
  }

  final MapController mapController;
  final AnimationController _controller;
  late final CurvedAnimation _curve;

  Tween<double> _latitude = Tween(begin: 0, end: 0);
  Tween<double> _longitude = Tween(begin: 0, end: 0);
  Tween<double> _zoom = Tween(begin: 0, end: 0);

  void animateTo(
    LatLng destination,
    double zoom, {
    Duration duration = const Duration(milliseconds: 700),
  }) {
    final camera = mapController.camera;
    _latitude = Tween(begin: camera.center.latitude, end: destination.latitude);
    _longitude = Tween(
      begin: camera.center.longitude,
      end: destination.longitude,
    );
    _zoom = Tween(begin: camera.zoom, end: zoom);

    _controller.duration = duration;
    _controller.forward(from: 0);
  }

  /// Stops a flight in progress, e.g. when the user starts dragging the map.
  void stop() {
    if (_controller.isAnimating) _controller.stop();
  }

  void _tick() {
    final t = _curve.value;
    mapController.move(
      LatLng(_latitude.transform(t), _longitude.transform(t)),
      _zoom.transform(t),
    );
  }

  void dispose() {
    _curve.dispose();
    _controller.dispose();
  }
}
