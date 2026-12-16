import 'package:json_annotation/json_annotation.dart';
part 'ranking.g.dart';

enum RankType { local, global }

@JsonSerializable()
class RankingPage {
  final List<RankingEntry> items;
  final bool hasNext;

  RankingPage({required this.items, required this.hasNext});

  factory RankingPage.fromJson(Map<String, dynamic> json) =>
      _$RankingPageFromJson(json);

  Map<String, dynamic> toJson() => _$RankingPageToJson(this);
}

@JsonSerializable()
class RankingEntry {
  final int rank;
  final String userId;
  final String nickname;
  final String region;
  final int level;
  final int experience;
  final String? photoUrl;

  RankingEntry({
    required this.rank,
    required this.userId,
    required this.nickname,
    required this.region,
    required this.level,
    required this.experience,
    this.photoUrl,
  });

  factory RankingEntry.fromJson(Map<String, dynamic> json) =>
      _$RankingEntryFromJson(json);

  Map<String, dynamic> toJson() => _$RankingEntryToJson(this);
}

@JsonSerializable()
class Ranking {
  final RankingPage leaderboard;
  final RankingEntry currentUser;

  Ranking({required this.leaderboard, required this.currentUser});

  factory Ranking.fromJson(Map<String, dynamic> json) =>
      _$RankingFromJson(json);

  Map<String, dynamic> toJson() => _$RankingToJson(this);
}
