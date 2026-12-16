import 'package:json_annotation/json_annotation.dart';
part 'receipt_scan.g.dart';

@JsonEnum(fieldRename: .screamingSnake)
enum ReceiptScanStatus {
  zaakceptowany,
  doWeryfikacji,
  odrzucony,
  oczekujacy,
  przetwarzany;

  bool get isFinal => this != oczekujacy && this != przetwarzany;
}

@JsonSerializable()
class ReceiptScan {
  final String id;
  final ReceiptScanStatus status;
  final String? storeName;
  final double? depositAmount;
  final int pointsAwarded;
  final DateTime scannedAt;
  final int bottlesCount;

  ReceiptScan({
    required this.id,
    required this.status,
    required this.storeName,
    required this.depositAmount,
    required this.pointsAwarded,
    required this.scannedAt,
    required this.bottlesCount,
  });

  factory ReceiptScan.fromJson(Map<String, dynamic> json) =>
      _$ReceiptScanFromJson(json);

  Map<String, dynamic> toJson() => _$ReceiptScanToJson(this);
}
