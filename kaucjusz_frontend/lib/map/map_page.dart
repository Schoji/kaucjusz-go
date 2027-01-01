import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:flutter_svg/svg.dart';
import 'package:geolocator/geolocator.dart';
import 'package:kaucjusz_go/map/machine_info.dart';
import 'package:kaucjusz_go/map/widgets/draggable_sheet.dart';
import 'package:kaucjusz_go/map/widgets/user_location_dot.dart';
import 'package:kaucjusz_go/models/reviews.dart';
import 'package:kaucjusz_go/models/vending_machine.dart';
import 'package:kaucjusz_go/models/vending_machine_details.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/geolocation_service.dart';
import 'package:kaucjusz_go/service/recent_search_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/settings/settings_page.dart';
import 'package:kaucjusz_go/widgets/animations/map_camera_animator.dart';
import 'package:kaucjusz_go/widgets/animations/press_bounce.dart';
import 'package:kaucjusz_go/widgets/user_avatar.dart';

import 'package:latlong2/latlong.dart';
import 'package:url_launcher/url_launcher.dart';

const maxSize = 0.92;
const initialZoom = 14.0;
const selectZoom = 16.0;
const defaultCenter = LatLng(53.4285, 14.5528);
const cartoKey = String.fromEnvironment('CARTO_KEY');

class MapPage extends StatefulWidget {
  const MapPage({super.key, required this.onSheetVisibilityChanged});

  final ValueChanged<bool> onSheetVisibilityChanged;

  @override
  State<MapPage> createState() => _MapPageState();
}

class _MapPageState extends State<MapPage> with TickerProviderStateMixin {
  double peekSize = 0.35;
  final db = DatabaseService();
  bool isOpen = false;
  bool wasOpen = false;
  DraggableScrollableController sheetController =
      DraggableScrollableController();
  ScrollController scrollController = ScrollController();

  double get _radius => _nearby ? 1000 : 10000;

  Future<List<VendingMachine>> _fetchMachines(LatLng center) async {
    final machines = await db.getVendingMachines(
      center,
      _radius,
      _onlyOpen ? true : null,
      _onlyTopRated ? true : null,
    );
    _lastFetchCenter = center;
    return machines;
  }

  bool _movedFarEnough(LatLng center) {
    final last = _lastFetchCenter;
    if (last == null) return true;
    return const Distance()(last, center) >= _radius / 4;
  }

  VendingMachine? selectedMachine;

  late final Future<List<VendingMachine>> _vendingMachineFuture;
  Future<VendingMachineDetails>? _detailsFuture;
  Future<Reviews>? _reviewsFuture;
  List<VendingMachine> _vendingMachines = [];

  final MapController mapController = MapController();
  late final MapCameraAnimator _cameraAnimator = MapCameraAnimator(
    mapController: mapController,
    vsync: this,
  );
  final NetworkTileProvider _tileProvider = NetworkTileProvider();
  final _tileReset = StreamController<void>.broadcast();
  Timer? _tileRetry;

  LatLng? userPosition;
  StreamSubscription<Position>? _positionSub;
  bool _centeredOnUser = false;
  bool mapReady = false;
  bool _onlyOpen = false;
  bool _onlyTopRated = false;
  bool _nearby = false;

  Timer? moveDebounce;
  LatLng? _lastFetchCenter;

  void onSheetChanged() {
    if (!sheetController.isAttached) {
      return;
    }

    wasOpen = isOpen;
    isOpen = sheetController.size > 0.01;

    if (wasOpen != isOpen) {
      setState(() {});
      widget.onSheetVisibilityChanged(isOpen);
    }
  }

  void _centerOnUserOnce() {
    final position = userPosition;
    if (_centeredOnUser || !mapReady || position == null) return;
    mapController.move(position, initialZoom);
    _centeredOnUser = true;
  }

  Future<List<VendingMachine>> loadNearby() async {
    LatLng center = defaultCenter;
    try {
      final position = await GeolocationService().determinePosition();
      center = LatLng(position.latitude, position.longitude);
      if (!mounted) return [];
      setState(() => userPosition = center);
      _positionSub ??=
          Geolocator.getPositionStream(
            locationSettings: const LocationSettings(distanceFilter: 20),
          ).listen((position) {
            if (!mounted) return;
            setState(
              () =>
                  userPosition = LatLng(position.latitude, position.longitude),
            );
          });

      _centerOnUserOnce();
    } on LocationFailure catch (failure) {
      if (!mounted) return [];
      final message = switch (failure) {
        LocationFailure.serviceDisabled =>
          "Lokalizacja w telefonie jest wyłączona",
        LocationFailure.denied =>
          "Bez zgody na lokalizację pokazujemy Szczecin",
        LocationFailure.deniedForever =>
          "Zgoda na lokalizację jest zablokowana",
        LocationFailure.timeout =>
          "Nie udało się ustalić lokalizacji, pokazujemy Szczecin",
      };

      final SnackBarAction? action = switch (failure) {
        LocationFailure.serviceDisabled => SnackBarAction(
          label: "Włącz",
          onPressed: () => Geolocator.openLocationSettings(),
        ),
        LocationFailure.deniedForever => SnackBarAction(
          label: "Ustawienia",
          onPressed: () => Geolocator.openAppSettings(),
        ),
        LocationFailure.denied || LocationFailure.timeout => null,
      };

      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text(message), action: action));
    } catch (error) {
      debugPrint(error.toString());
    }
    try {
      return await _fetchMachines(center);
    } catch (error) {
      debugPrint(error.toString());
      _showLoadError();
      return [];
    }
  }

  // flutter_map never asks again for a tile that failed, so after a break in
  // the connection the map would stay empty.
  void _retryTiles() {
    if (_tileRetry?.isActive ?? false) return;
    _tileRetry = Timer(const Duration(seconds: 5), () => _tileReset.add(null));
  }

  void _showLoadError() {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: const Text("Nie udało się pobrać kaucjomatów"),
        action: SnackBarAction(
          label: "Ponów",
          onPressed: () => loadAround(mapController.camera.center),
        ),
      ),
    );
  }

  Future<void> loadAround(LatLng center) async {
    try {
      final machines = await _fetchMachines(center);
      if (!mounted) return;
      setState(() => _vendingMachines = machines);
      if (machines.isEmpty && (_onlyOpen || _onlyTopRated || _nearby)) {
        ScaffoldMessenger.of(context).clearSnackBars();
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text("Brak kaucjomatów dla wybranych filtrów"),
          ),
        );
      }
    } catch (error) {
      debugPrint(error.toString());
      _showLoadError();
    }
  }

  Future<void> selectMachine(VendingMachine machine) async {
    if (selectedMachine?.id != machine.id) {
      await sheetController.animateTo(
        0.0,
        duration: Duration(milliseconds: 250),
        curve: Curves.easeInOut,
      );
    }
    setState(() {
      selectedMachine = machine;
      _detailsFuture = db.getVendingMachine(machine.id);
      _reviewsFuture = db.getReviews(machine.id);
    });

    _cameraAnimator.animateTo(
      LatLng(machine.latitude, machine.longitude),
      selectZoom,
    );

    sheetController.animateTo(
      peekSize,
      duration: Duration(milliseconds: 100),
      curve: Curves.easeInOut,
    );
  }

  Future<void> onSearchResultTap(
    SearchController controller,
    VendingMachine machine,
  ) async {
    controller.closeView(machine.name);
    await RecentSearchService().add(machine.id);
    await selectMachine(machine);
  }

  @override
  void initState() {
    super.initState();
    _vendingMachineFuture = loadNearby().then(
      (value) => _vendingMachines = value,
    );
    sheetController.addListener(onSheetChanged);
  }

  @override
  void dispose() {
    sheetController.removeListener(onSheetChanged);
    sheetController.dispose();
    scrollController.dispose();
    moveDebounce?.cancel();
    _tileRetry?.cancel();
    _tileReset.close();
    _positionSub?.cancel();
    _cameraAnimator.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final brightness = t.brightness;
    return Stack(
      children: [
        FlutterMap(
          mapController: mapController,
          options: MapOptions(
            interactionOptions: const InteractionOptions(
              flags: InteractiveFlag.all & ~InteractiveFlag.rotate,
            ),
            onMapReady: () {
              mapReady = true;
              _centerOnUserOnce();
            },
            onPositionChanged: (camera, hasGesture) {
              if (!hasGesture) return;
              _cameraAnimator.stop();

              moveDebounce?.cancel();
              moveDebounce = Timer(const Duration(milliseconds: 500), () {
                if (!_movedFarEnough(camera.center)) return;
                loadAround(camera.center);
              });
            },
            initialCenter: defaultCenter,
            initialZoom: initialZoom,
            minZoom: 5.8,
            maxZoom: 18,
            // TODO: cameraConstraint
          ),
          children: [
            TileLayer(
              urlTemplate:
                  'https://basemaps.cartocdn.com/${brightness == .dark ? "dark_all" : "rastertiles/voyager"}/{z}/{x}/{y}{r}.png?key=$cartoKey',
              retinaMode: RetinaMode.isHighDensity(context),
              userAgentPackageName: "kaucjuszteam.kaucjuszgo",
              tileProvider: _tileProvider,
              reset: _tileReset.stream,
              evictErrorTileStrategy: .dispose,
              errorTileCallback: (_, _, _) => _retryTiles(),
            ),
            FutureBuilder(
              future: _vendingMachineFuture,
              builder: (context, asyncSnapshot) {
                if (asyncSnapshot.hasError) {
                  print(asyncSnapshot.error);
                }

                if (asyncSnapshot.connectionState == .done) {
                  return MarkerLayer(
                    markers: [
                      ..._vendingMachines.map(
                        (machine) => Marker(
                          height: 64,
                          width: 64,
                          alignment: Alignment.topCenter,
                          point: LatLng(machine.latitude, machine.longitude),
                          child: GestureDetector(
                            onTap: () async => await selectMachine(machine),
                            child: AnimatedScale(
                              scale: isOpen && selectedMachine?.id == machine.id
                                  ? 1.3
                                  : 1.0,
                              duration: Duration(milliseconds: 150),
                              curve: Curves.easeOutBack,
                              child: SvgPicture.asset(
                                "assets/${brightness == .light ? "pin_bottle_light.svg" : "pin_bottle_dark.svg"}",
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  );
                }
                return Container();
              },
            ),
            if (userPosition != null)
              MarkerLayer(
                markers: [
                  Marker(
                    point: userPosition!,
                    width: 20,
                    height: 20,
                    child: const UserLocationDot(),
                  ),
                ],
              ),
            RichAttributionWidget(
              popupInitialDisplayDuration: const Duration(seconds: 5),
              openButton: (context, open) => IconButton(
                onPressed: open,
                tooltip: 'Attributions',
                icon: Icon(
                  Icons.info_outlined,
                  color: Theme.of(context).colorScheme.onSurface,
                  size: 24,
                ),
              ),
              attributions: [
                TextSourceAttribution(
                  'OpenStreetMap contributors',
                  onTap: () => launchUrl(
                    Uri.parse('https://www.openstreetmap.org/copyright'),
                  ),
                ),
                TextSourceAttribution(
                  'CARTO',
                  onTap: () =>
                      launchUrl(Uri.parse('https://carto.com/attribution/')),
                ),
              ],
            ),
          ],
        ),
        SafeArea(
          child: Padding(
            padding: const EdgeInsets.all(16.0),
            child: Column(
              spacing: 10,
              children: [
                SearchAnchor.bar(
                  barElevation: WidgetStatePropertyAll(1),
                  barPadding: WidgetStatePropertyAll(EdgeInsets.only(left: 16)),
                  barHintText: "Szukaj kaucjomatu",
                  barTrailing: [
                    Padding(
                      padding: EdgeInsets.only(left: 16, right: 8),
                      child: Icon(Icons.search),
                    ),
                    GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onTap: () => Navigator.push(
                        context,
                        MaterialPageRoute<void>(
                          builder: (context) => const SettingsPage(),
                        ),
                      ),
                      child: Padding(
                        padding: const EdgeInsets.only(
                          left: 8,
                          right: 16,
                          top: 12,
                          bottom: 12,
                        ),
                        child: UserAvatar(
                          photoUrl: UserService().profile?.photoUrl,
                        ),
                      ),
                    ),
                  ],
                  barLeading: SizedBox.shrink(),
                  suggestionsBuilder:
                      (BuildContext context, SearchController controller) {
                        final userInput = controller.text.trim().toLowerCase();

                        final recentMachinesId = RecentSearchService().load();
                        final recentMachines = recentMachinesId
                            .map(
                              (id) => _vendingMachines
                                  .where((machine) => machine.id == id)
                                  .firstOrNull,
                            )
                            .nonNulls;

                        if (userInput.isEmpty) {
                          if (recentMachines.isNotEmpty) {
                            return [
                              Padding(
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 24,
                                ),
                                child: Text(
                                  "Ostatnie",
                                  style: t.textTheme.titleSmall,
                                ),
                              ),
                              ...recentMachines.map(
                                (machine) => ListTile(
                                  leading: Icon(Icons.history),
                                  title: Text(machine.name),
                                  subtitle: Text(machine.address),
                                  trailing: Icon(Icons.arrow_right),
                                  onTap: () =>
                                      onSearchResultTap(controller, machine),
                                ),
                              ),
                            ];
                          } else {
                            return [
                              Padding(
                                padding: const EdgeInsets.all(24.0),
                                child: Text(
                                  "Brak ostatnio wyszukiwanych kaucjomatów",
                                ),
                              ),
                            ];
                          }
                        } else {
                          final searchedVendingMachines = _vendingMachines
                              .where(
                                (machine) =>
                                    machine.name.toLowerCase().contains(
                                      userInput,
                                    ) ||
                                    machine.address.toLowerCase().contains(
                                      userInput,
                                    ),
                              );
                          if (searchedVendingMachines.isNotEmpty) {
                            return searchedVendingMachines.map(
                              (machine) => ListTile(
                                leading: SizedBox(
                                  width: 40,
                                  child: Column(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      Icon(Icons.location_on_outlined),
                                      FittedBox(
                                        fit: BoxFit.scaleDown,
                                        child: Text(
                                          formatDistance(
                                            distanceToMachine(
                                              machine,
                                              userPosition,
                                            ),
                                          ),
                                          style: t.textTheme.labelSmall,
                                          maxLines: 1,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                                title: Text(machine.name),
                                subtitle: Text(machine.address),
                                onTap: () =>
                                    onSearchResultTap(controller, machine),
                              ),
                            );
                          } else {
                            return [
                              ListTile(
                                leading: Icon(Icons.search_off),
                                title: Text(
                                  "Nie znaleziono kaucjomatu",
                                  style: t.textTheme.bodyLarge,
                                ),
                              ),
                            ];
                          }
                        }
                      },
                ),
                SingleChildScrollView(
                  scrollDirection: .horizontal,
                  child: Row(
                    mainAxisAlignment: .start,
                    spacing: 10,
                    children: [
                      FilterChip.elevated(
                        shape: const StadiumBorder(),
                        label: Text("Otwarte"),
                        selected: _onlyOpen,
                        materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                        onSelected: (value) {
                          setState(() => _onlyOpen = value);
                          loadAround(mapController.camera.center);
                        },
                      ),
                      FilterChip.elevated(
                        shape: const StadiumBorder(),
                        selected: _nearby,
                        label: Text("W pobliżu"),
                        materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                        onSelected: (value) {
                          setState(() => _nearby = value);
                          loadAround(mapController.camera.center);
                        },
                      ),
                      FilterChip.elevated(
                        shape: const StadiumBorder(),
                        selected: _onlyTopRated,
                        label: Text("Ocena 4,5+"),
                        materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                        onSelected: (value) {
                          setState(() => _onlyTopRated = value);
                          loadAround(mapController.camera.center);
                        },
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
        SafeArea(
          child: Align(
            alignment: .bottomRight,
            child: Padding(
              padding: const .only(right: 8, bottom: 120),
              child: PressBounce(
                child: IconButton.filledTonal(
                  onPressed: () {
                    final position = userPosition;
                    if (position != null) {
                      _cameraAnimator.animateTo(position, initialZoom);
                    }
                  },
                  icon: Icon(Icons.my_location_rounded),
                ),
              ),
            ),
          ),
        ),
        DraggableSheet(
          vendingMachine: selectedMachine,
          userPosition: userPosition,
          detailsFuture: _detailsFuture,
          sheetController: sheetController,
          reviewsFuture: _reviewsFuture,
          onReviewAdded: () {
            final machine = selectedMachine;
            if (machine == null) return;
            setState(() {
              _detailsFuture = db.getVendingMachine(machine.id);
              _reviewsFuture = db.getReviews(machine.id);
            });
          },
          onPeekSizeChanged: (value) async {
            setState(() {
              peekSize = value;
            });
            if (selectedMachine != null) {
              await sheetController.animateTo(
                value,
                duration: Duration(milliseconds: 100),
                curve: Curves.easeInOut,
              );
            }
          },
        ),
      ],
    );
  }
}
