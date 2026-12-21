import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/ranking.dart';
import 'package:kaucjusz_go/rank/widgets/podium_place.dart';
import 'package:kaucjusz_go/rank/widgets/rank_row.dart';
import 'package:kaucjusz_go/rank/widgets/rank_type_switch.dart';
import 'package:kaucjusz_go/service/database_service.dart';

class RankPage extends StatefulWidget {
  const RankPage({super.key, required this.isActive});

  final bool isActive;

  @override
  State<RankPage> createState() => _RankPageState();
}

class _RankPageState extends State<RankPage> {
  RankType selectedRank = .local;

  late Future<Map<RankType, Ranking>> rankingFuture;
  bool _isLoading = false;
  final db = DatabaseService();

  Future<Map<RankType, Ranking>> _loadRankings() async {
    _isLoading = true;
    try {
      final (local, global) = await (
        db.getRanking(.local),
        db.getRanking(.global),
      ).wait;
      return {.local: local, .global: global};
    } finally {
      _isLoading = false;
    }
  }

  void _refreshRankings() {
    if (_isLoading) return;
    final future = _loadRankings();
    future.then((_) {
      if (!mounted) return;
      setState(() {
        rankingFuture = future;
      });
    }, onError: (Object error) => debugPrint(error.toString()));
  }

  void _retryRankings() {
    if (_isLoading) return;
    setState(() {
      rankingFuture = _loadRankings()..ignore();
    });
  }

  @override
  void initState() {
    super.initState();
    rankingFuture = _loadRankings();
  }

  @override
  void didUpdateWidget(RankPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.isActive && !oldWidget.isActive) {
      _refreshRankings();
    }
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return FutureBuilder(
      future: rankingFuture,
      builder: (context, snapshot) {
        if (snapshot.connectionState == .waiting && !snapshot.hasData) {
          return Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(
            child: Padding(
              padding: const EdgeInsets.all(20),
              child: Column(
                mainAxisAlignment: .center,
                spacing: 12,
                children: [
                  Text(
                    "Nie udało się pobrać rankingu",
                    style: t.textTheme.titleMedium,
                    textAlign: .center,
                  ),
                  FilledButton(
                    onPressed: _retryRankings,
                    child: const Text("Spróbuj ponownie"),
                  ),
                ],
              ),
            ),
          );
        }

        final Ranking? rankingData = snapshot.data![selectedRank];
        if (rankingData == null) {
          return Container();
        }
        final top3 = rankingData.leaderboard.items.take(3);
        final rest = rankingData.leaderboard.items.skip(3);

        final currentUser = rankingData.currentUser;
        final isCurrentUserInTop = rankingData.leaderboard.items.any(
          (user) => user.userId == currentUser.userId,
        );

        return Padding(
          padding: const EdgeInsets.only(top: 16, left: 20, right: 20),
          child: Column(
            spacing: 8,
            children: [
              RankTypeSwitch(
                onChanged: (value) {
                  setState(() {
                    selectedRank = value;
                  });
                },
                selected: selectedRank,
              ),

              Expanded(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.only(bottom: 16),
                  child: Column(
                    spacing: 4,
                    mainAxisSize: .min,
                    children: [
                      Container(
                        padding: .only(left: 8, right: 8, bottom: 16),
                        clipBehavior: .antiAlias,
                        decoration: BoxDecoration(
                          color: t.colorScheme.surfaceContainer,
                          borderRadius: BorderRadius.only(
                            topLeft: .circular(20),
                            topRight: .circular(20),
                            bottomLeft: .circular(4),
                            bottomRight: .circular(4),
                          ),
                        ),

                        child: Row(
                          crossAxisAlignment: CrossAxisAlignment.end,
                          children: [
                            if (rankingData.leaderboard.items case [
                              final first,
                              final second,
                              final third,
                              ...,
                            ]) ...[
                              PodiumPlace(
                                username: second.nickname,
                                userLevel: second.level,
                                place: second.rank,
                                photoUrl: second.photoUrl,
                              ),
                              PodiumPlace(
                                username: first.nickname,
                                userLevel: first.level,
                                place: first.rank,
                                photoUrl: first.photoUrl,
                              ),
                              PodiumPlace(
                                username: third.nickname,
                                userLevel: third.level,
                                place: third.rank,
                                photoUrl: third.photoUrl,
                              ),
                            ] else
                              ...top3.map(
                                (user) => PodiumPlace(
                                  username: user.nickname,
                                  userLevel: user.level,
                                  place: user.rank,
                                  photoUrl: user.photoUrl,
                                ),
                              ),
                          ],
                        ),
                      ),

                      ...rest.map(
                        (user) => user.userId == currentUser.userId
                            ? RankRow.user(
                                place: currentUser.rank,
                                username: currentUser.nickname,
                                level: currentUser.level,
                              )
                            : RankRow(
                                place: user.rank,
                                username: user.nickname,
                                level: user.level,
                                photoUrl: user.photoUrl,
                              ),
                      ),
                    ],
                  ),
                ),
              ),
              if (!isCurrentUserInTop)
                Padding(
                  padding: const EdgeInsets.only(bottom: 20),
                  child: RankRow.user(
                    place: currentUser.rank,
                    username: currentUser.nickname,
                    level: currentUser.level,
                  ),
                ),
            ],
          ),
        );
      },
    );
  }
}
