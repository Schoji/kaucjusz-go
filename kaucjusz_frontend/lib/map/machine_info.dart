import 'package:kaucjusz_go/models/vending_machine.dart';
import 'package:kaucjusz_go/models/vending_machine_details.dart';
import 'package:latlong2/latlong.dart';

String formatDistance(double meters) {
  if (meters < 1000) return "${meters.round()} m";
  return "${(meters / 1000).toStringAsFixed(1)} km";
}

/// The server measures the distance from the searched point (the map centre),
/// so with a known user position it has to be counted again.
double distanceToMachine(VendingMachine machine, LatLng? userPosition) {
  if (userPosition == null) return machine.distance;
  return const Distance()(
    userPosition,
    LatLng(machine.latitude, machine.longitude),
  );
}

String openingHoursLabel(OpeningHours? hours, DateTime now) {
  final today = switch (now.weekday) {
    DateTime.monday => hours?.monday,
    DateTime.tuesday => hours?.tuesday,
    DateTime.wednesday => hours?.wednesday,
    DateTime.thursday => hours?.thursday,
    DateTime.friday => hours?.friday,
    DateTime.saturday => hours?.saturday,
    _ => hours?.sunday,
  };

  if (today == null || today.trim().isEmpty) {
    return "Godziny otwarcia nieznane";
  }
  return "Dziś: $today";
}
