// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'receipt_scan.dart';

// **************************************************************************
// JsonSerializableGenerator
// **************************************************************************

ReceiptScan _$ReceiptScanFromJson(Map<String, dynamic> json) => ReceiptScan(
  id: json['id'] as String,
  status: $enumDecode(_$ReceiptScanStatusEnumMap, json['status']),
  storeName: json['storeName'] as String?,
  depositAmount: (json['depositAmount'] as num?)?.toDouble(),
  pointsAwarded: (json['pointsAwarded'] as num).toInt(),
  scannedAt: DateTime.parse(json['scannedAt'] as String),
  bottlesCount: (json['bottlesCount'] as num).toInt(),
);

Map<String, dynamic> _$ReceiptScanToJson(ReceiptScan instance) =>
    <String, dynamic>{
      'id': instance.id,
      'status': _$ReceiptScanStatusEnumMap[instance.status]!,
      'storeName': instance.storeName,
      'depositAmount': instance.depositAmount,
      'pointsAwarded': instance.pointsAwarded,
      'scannedAt': instance.scannedAt.toIso8601String(),
      'bottlesCount': instance.bottlesCount,
    };

const _$ReceiptScanStatusEnumMap = {
  ReceiptScanStatus.zaakceptowany: 'ZAAKCEPTOWANY',
  ReceiptScanStatus.doWeryfikacji: 'DO_WERYFIKACJI',
  ReceiptScanStatus.odrzucony: 'ODRZUCONY',
  ReceiptScanStatus.oczekujacy: 'OCZEKUJACY',
  ReceiptScanStatus.przetwarzany: 'PRZETWARZANY',
};
