import 'package:flutter_test/flutter_test.dart';
import 'package:kaucjusz_go/map/machine_info.dart';
import 'package:kaucjusz_go/models/vending_machine.dart';
import 'package:kaucjusz_go/models/vending_machine_details.dart';
import 'package:latlong2/latlong.dart';

void main() {
  final machine = VendingMachine(
    id: "m1",
    name: "Lidl",
    address: "ul. Testowa 1",
    latitude: 53.4385,
    longitude: 14.5528,
    distance: 50,
    averageRating: 0,
    photoUrl: null,
    reviewsCount: 0,
    status: MachineStatus.active,
  );

  test("distance is shown in metres or kilometres", () {
    expect(formatDistance(120.4), "120 m");
    expect(formatDistance(1540), "1.5 km");
  });

  test("distance is counted from the user, not from the map centre", () {
    final distance = distanceToMachine(machine, const LatLng(53.4285, 14.5528));

    expect(distance, closeTo(1113, 5));
    expect(distanceToMachine(machine, null), 50);
  });

  test("opening hours are shown only when they are known", () {
    final monday = DateTime(2026, 12, 28);
    final hours = OpeningHours(monday: "06:00-22:00");

    expect(openingHoursLabel(hours, monday), "Dziś: 06:00-22:00");
    expect(
      openingHoursLabel(hours, monday.add(const Duration(days: 1))),
      "Godziny otwarcia nieznane",
    );
    expect(openingHoursLabel(null, monday), "Godziny otwarcia nieznane");
  });
}
