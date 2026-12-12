import 'package:json_annotation/json_annotation.dart';

part 'user_sync.g.dart';

@JsonSerializable()
class UserSync {
  final String id;
  final String email;
  final String nickname;
  final String region;
  final int currentPoints;
  final int lifetimePoints;
  final int currentStreak;
  final String? photoUrl;

  UserSync({
    required this.id,
    required this.email,
    required this.nickname,
    required this.region,
    required this.currentPoints,
    required this.lifetimePoints,
    required this.currentStreak,
    required this.photoUrl,
  });

  UserSync copyWith({
    String? id,
    String? email,
    String? nickname,
    String? region,
    String? photoUrl,
    int? currentPoints,
    int? lifetimePoints,
    int? currentStreak,
  }) {
    return UserSync(
      id: id ?? this.id,
      email: email ?? this.email,
      nickname: nickname ?? this.nickname,
      region: region ?? this.region,
      currentPoints: currentPoints ?? this.currentPoints,
      lifetimePoints: lifetimePoints ?? this.lifetimePoints,
      currentStreak: currentStreak ?? this.currentStreak,
      photoUrl: photoUrl ?? this.photoUrl,
    );
  }

  factory UserSync.fromJson(Map<String, dynamic> json) =>
      _$UserSyncFromJson(json);

  Map<String, dynamic> toJson() => _$UserSyncToJson(this);
}
