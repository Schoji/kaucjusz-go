import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/models/ranking.dart';
import 'package:kaucjusz_go/models/receipt_scan.dart';
import 'package:kaucjusz_go/models/reviews.dart';
import 'package:kaucjusz_go/models/user_sync.dart';
import 'package:kaucjusz_go/models/vending_machine.dart';
import 'dart:convert';
import 'package:http/http.dart' as http;
import 'package:kaucjusz_go/models/vending_machine_details.dart';
import 'package:kaucjusz_go/service/auth_service.dart';
import 'package:latlong2/latlong.dart';

class UserNotRegisteredException implements Exception {
  @override
  String toString() => 'UserNotRegisteredException';
}

class UserAlreadyExistsException implements Exception {
  @override
  String toString() => 'UserAlreadyExistsException';
}

class ServerErrorException implements Exception {
  @override
  String toString() => 'ServerErrorException';
}

const Duration timeoutDuration = Duration(seconds: 8);

class DatabaseService {
  // Set API_URL in dart_defines.json to point the app at another backend.
  final String databaseUrl = const String.fromEnvironment(
    "API_URL",
    defaultValue: "https://phustalk.pl:8086/api",
  );

  static final _databaseService = DatabaseService._internal();

  factory DatabaseService() {
    return _databaseService;
  }

  DatabaseService._internal();

  Future<List<VendingMachine>> getVendingMachines(
    LatLng coordinates,
    double radius, [
    bool? isOpen,
    bool? isTopRated,
  ]) async {
    final uri = Uri.parse("$databaseUrl/vending-machines").replace(
      queryParameters: {
        "longitude": coordinates.longitude.toString(),
        "latitude": coordinates.latitude.toString(),
        "radius": radius.toString(),
        if (isOpen != null) "isOpen": isOpen.toString(),
        if (isTopRated != null) "isTopRated": isTopRated.toString(),
      },
    );

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final List<dynamic> data = jsonDecode(response.body);
    return data
        .map((e) => VendingMachine.fromJson(e as Map<String, dynamic>))
        .toList();
  }

  Future<ReceiptScan> uploadReceipt(String imagePath, LatLng? location) async {
    final uri = Uri.parse("$databaseUrl/receipts");

    final request = http.MultipartRequest("POST", uri);
    request.headers.addAll(await _headers({}));
    request.files.add(await http.MultipartFile.fromPath("image", imagePath));
    if (location != null) {
      request.fields["longitude"] = location.longitude.toString();
      request.fields["latitude"] = location.latitude.toString();
    }

    final streamed = await request.send().timeout(timeoutDuration);
    final response = await http.Response.fromStream(streamed);

    if (response.statusCode != 202) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return ReceiptScan.fromJson(data as Map<String, dynamic>);
  }

  Future<ReceiptScan> getReceiptScan(String id) async {
    final uri = Uri.parse("$databaseUrl/receipts/$id");

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return ReceiptScan.fromJson(data as Map<String, dynamic>);
  }

  Future<VendingMachineDetails> getVendingMachine(String id) async {
    final uri = Uri.parse("$databaseUrl/vending-machines/$id");

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return VendingMachineDetails.fromJson(data as Map<String, dynamic>);
  }

  Future<Reviews> getReviews(String id) async {
    final uri = Uri.parse("$databaseUrl/vending-machines/$id/reviews");

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return Reviews.fromJson(data as Map<String, dynamic>);
  }

  Future<UserSync> syncUser() async {
    final uri = Uri.parse("$databaseUrl/users/sync");

    final response = await http
        .post(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
        )
        .timeout(timeoutDuration);

    if (response.statusCode == 404) {
      throw UserNotRegisteredException();
    } else if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return UserSync.fromJson(data as Map<String, dynamic>);
  }

  Future<UserSync> register(String nickname, String region) async {
    final uri = Uri.parse("$databaseUrl/users/register");

    final response = await http
        .post(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
          body: jsonEncode({"nickname": nickname, "region": region}),
        )
        .timeout(timeoutDuration);

    if (response.statusCode == 409) {
      throw UserAlreadyExistsException();
    } else if (response.statusCode != 201) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);

    return UserSync.fromJson(data as Map<String, dynamic>);
  }

  Future<void> patchUser(String? nickname, String? region) async {
    final uri = Uri.parse("$databaseUrl/users/me");

    final response = await http
        .post(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
          body: jsonEncode({"nickname": nickname, "region": region}),
        )
        .timeout(timeoutDuration);

    if (response.statusCode != 201) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }
  }

  Future<PetState> getPet() async {
    final uri = Uri.parse("$databaseUrl/pet");

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return PetState.fromJson(data as Map<String, dynamic>);
  }

  Future<PetSyncResponse> postPetSync(PetSync sync) async {
    final uri = Uri.parse("$databaseUrl/pet/sync");

    final response = await http
        .post(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
          body: jsonEncode(sync.toJson()),
        )
        .timeout(timeoutDuration);

    if (response.statusCode != 200 && response.statusCode != 201) {
      throw ServerErrorException();
    } // todo: deal with 409

    final data = jsonDecode(response.body);
    return PetSyncResponse.fromJson(data as Map<String, dynamic>);
  }

  Future<PetState> patchPetName(String newName) async {
    final uri = Uri.parse("$databaseUrl/pet");

    final response = await http
        .patch(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
          body: jsonEncode({"name": newName}),
        )
        .timeout(timeoutDuration);

    if (response.statusCode != 200 && response.statusCode != 201) {
      throw ServerErrorException();
    } // todo: deal with 409

    final data = jsonDecode(response.body);
    return PetState.fromJson(data as Map<String, dynamic>);
  }

  Future<void> addReview(
    int rating,
    String? comment,
    String vendingMachineId,
  ) async {
    final uri = Uri.parse(
      "$databaseUrl/vending-machines/$vendingMachineId/reviews",
    );

    final response = await http
        .post(
          uri,
          headers: await _headers({"Content-Type": "application/json"}),
          body: jsonEncode({"rating": rating, "comment": comment}),
        )
        .timeout(timeoutDuration);

    if (response.statusCode != 201) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }
  }

  Future<Ranking> getRanking(RankType type) async {
    final uri = Uri.parse("$databaseUrl/rankings/${type.name}");

    final response = await http
        .get(uri, headers: await _headers({}))
        .timeout(timeoutDuration);

    if (response.statusCode != 200) {
      throw Exception("HTTP ${response.statusCode}: ${response.body}");
    }

    final data = jsonDecode(response.body);
    return Ranking.fromJson(data as Map<String, dynamic>);
  }

  Future<Map<String, String>> _headers(
    Map<String, String> additionalHeaders,
  ) async {
    final token = await AuthService().currentUser?.getIdToken();

    if (token == null) {
      throw StateError("Brak zalogowanego użytkownika");
    }

    return {
      "Authorization": "Bearer $token",
      "Accept": "application/json",
      ...additionalHeaders,
    };
  }
}
