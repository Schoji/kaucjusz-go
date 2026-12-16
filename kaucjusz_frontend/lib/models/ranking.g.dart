// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'ranking.dart';

// **************************************************************************
// JsonSerializableGenerator
// **************************************************************************

RankingPage _$RankingPageFromJson(Map<String, dynamic> json) => RankingPage(
  items: (json['items'] as List<dynamic>)
      .map((e) => RankingEntry.fromJson(e as Map<String, dynamic>))
      .toList(),
  hasNext: json['hasNext'] as bool,
);

Map<String, dynamic> _$RankingPageToJson(RankingPage instance) =>
    <String, dynamic>{'items': instance.items, 'hasNext': instance.hasNext};

RankingEntry _$RankingEntryFromJson(Map<String, dynamic> json) => RankingEntry(
  rank: (json['rank'] as num).toInt(),
  userId: json['userId'] as String,
  nickname: json['nickname'] as String,
  region: json['region'] as String,
  level: (json['level'] as num).toInt(),
  experience: (json['experience'] as num).toInt(),
  photoUrl: json['photoUrl'] as String?,
);

Map<String, dynamic> _$RankingEntryToJson(RankingEntry instance) =>
    <String, dynamic>{
      'rank': instance.rank,
      'userId': instance.userId,
      'nickname': instance.nickname,
      'region': instance.region,
      'level': instance.level,
      'experience': instance.experience,
      'photoUrl': instance.photoUrl,
    };

Ranking _$RankingFromJson(Map<String, dynamic> json) => Ranking(
  leaderboard: RankingPage.fromJson(
    json['leaderboard'] as Map<String, dynamic>,
  ),
  currentUser: RankingEntry.fromJson(
    json['currentUser'] as Map<String, dynamic>,
  ),
);

Map<String, dynamic> _$RankingToJson(Ranking instance) => <String, dynamic>{
  'leaderboard': instance.leaderboard,
  'currentUser': instance.currentUser,
};
