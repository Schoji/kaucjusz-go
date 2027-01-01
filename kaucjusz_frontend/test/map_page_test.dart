import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:kaucjusz_go/map/map_page.dart';

import 'support.dart';

const _machine = {
  "id": "m1",
  "name": "Lidl",
  "address": "ul. Testowa 1",
  "latitude": 53.4285,
  "longitude": 14.5528,
  "distance": 0.0,
  "averageRating": 4.5,
  "photoUrl": null,
  "reviewsCount": 2,
  "status": "ACTIVE",
};

http.Response _server(http.Request request) {
  final path = request.url.path;
  if (path.endsWith("/vending-machines")) return json([_machine]);
  if (path.endsWith("/reviews")) {
    return json({"items": [], "page": 0, "totalElements": 0});
  }
  if (path.endsWith("/m1")) {
    return json({
      "id": "m1",
      "openingHours": null,
      "reviewsCount": 2,
      "averageRating": 4.5,
    });
  }
  return http.Response("", 404); // map tiles
}

class _FakeTile extends Fake implements TileImage {}

void main() {
  setUp(() async {
    await setUpApp();
    // 0 = denied: the user refuses the location permission.
    mockChannel(
      "flutter.baseflow.com/geolocator",
      (call) async => call.method == "isLocationServiceEnabled" ? true : 0,
    );
  });

  Future<void> openMap(WidgetTester tester) async {
    usePhoneScreen(tester);
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(body: MapPage(onSheetVisibilityChanged: (_) {})),
      ),
    );
    await tester.pump(const Duration(seconds: 1));
    await tester.pump(const Duration(seconds: 1));
  }

  Future<void> closeMap(WidgetTester tester) async {
    await tester.pumpWidget(const SizedBox());
    await tester.pump(const Duration(seconds: 30));
  }

  testWidgets("without the location permission the map shows Szczecin", (
    tester,
  ) async {
    Uri? search;
    await withServer(
      (request) {
        if (request.url.path.endsWith("/vending-machines")) {
          search = request.url;
        }
        return _server(request);
      },
      () async {
        await openMap(tester);

        expect(
          find.text("Bez zgody na lokalizację pokazujemy Szczecin"),
          findsOneWidget,
        );
        expect(search!.queryParameters["latitude"], "53.4285");
        expect(search!.queryParameters["longitude"], "14.5528");
        await closeMap(tester);
      },
    );
  });

  testWidgets("without a GPS signal the map still loads machines", (
    tester,
  ) async {
    mockChannel("flutter.baseflow.com/geolocator", (call) async {
      return switch (call.method) {
        "isLocationServiceEnabled" => true,
        "checkPermission" => 2, // allowed while the app is in use
        "getCurrentPosition" => await Completer<Object?>().future,
        _ => null,
      };
    });
    Uri? search;
    await withServer(
      (request) {
        if (request.url.path.endsWith("/vending-machines")) {
          search = request.url;
        }
        return _server(request);
      },
      () async {
        await openMap(tester);
        expect(search, isNull);
        await tester.pump(const Duration(seconds: 8));
        await tester.pump(const Duration(seconds: 1));

        expect(
          find.text("Nie udało się ustalić lokalizacji, pokazujemy Szczecin"),
          findsOneWidget,
        );
        expect(search!.queryParameters["latitude"], "53.4285");
        await closeMap(tester);
      },
    );
  });

  testWidgets("the user is told when machines cannot be loaded", (
    tester,
  ) async {
    await withServer((_) => offline(), () async {
      await openMap(tester);
      ScaffoldMessenger.of(
        tester.element(find.byType(MapPage)),
      ).removeCurrentSnackBar();
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 1));

      expect(find.text("Nie udało się pobrać kaucjomatów"), findsOneWidget);
      expect(find.text("Ponów"), findsOneWidget);
      await closeMap(tester);
    });
  });

  testWidgets("the rating filter has the same limit as the server", (
    tester,
  ) async {
    await withServer(_server, () async {
      await openMap(tester);

      expect(find.text("Ocena 4,5+"), findsOneWidget);
      await closeMap(tester);
    });
  });

  testWidgets("a map tile that failed is requested again", (tester) async {
    await withServer(_server, () async {
      await openMap(tester);
      final layer = tester.widget<TileLayer>(find.byType(TileLayer));
      var resets = 0;
      layer.reset!.listen((_) => resets++);

      layer.errorTileCallback!(_FakeTile(), "offline", null);
      layer.errorTileCallback!(_FakeTile(), "offline", null);
      await tester.pump(const Duration(seconds: 4));
      expect(resets, 0);
      await tester.pump(const Duration(seconds: 2));
      expect(resets, 1, reason: "many failed tiles cause one reload");

      await closeMap(tester);
    });
  });
}
