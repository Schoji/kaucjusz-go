import 'package:flutter/material.dart';
import 'package:kaucjusz_go/models/ranking.dart';
import 'package:kaucjusz_go/rank/widgets/podium_place.dart';
import 'package:kaucjusz_go/rank/widgets/rank_row.dart';
import 'package:kaucjusz_go/rank/widgets/rank_type_switch.dart';
import 'package:kaucjusz_go/service/database_service.dart';

class RankPage extends StatefulWidget {
  const RankPage({super.key});

  @override
  State<RankPage> createState() => _RankPageState();
}

class _RankPageState extends State<RankPage>
    with SingleTickerProviderStateMixin {
  RankType selectedRank = .local;

  late final _controller = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 50),
  )..repeat();

  late Future<Ranking> rankingFuture;
  final db = DatabaseService();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  void initState() {
    super.initState();
    rankingFuture = db.getRanking(selectedRank);
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return FutureBuilder(
      future: rankingFuture,
      builder: (context, snapshot) {
        if (snapshot.connectionState == .waiting) {
          return Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return Center(child: Text("Bład: ${snapshot.error.toString()}"));
        }

        final Ranking? rankingData = snapshot.data;
        if (rankingData == null) {
          return Container();
        }
        final top3 = rankingData.leaderboard.items.take(3);
        final rest = rankingData.leaderboard.items.skip(3);

        final currentUser = rankingData.currentUser;
        final isCurrentUserInTop = rankingData.leaderboard.items.any(
          (user) => user.userId == currentUser.userId,
        );

        return Stack(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 16, horizontal: 20),
              child: Column(
                spacing: 8,
                children: [
                  RankTypeSwitch(
                    onChanged: (value) {
                      setState(() {
                        selectedRank = value;
                        rankingFuture = db.getRanking(selectedRank);
                      });
                    },
                    selected: selectedRank,
                  ),

                  Expanded(
                    child: SingleChildScrollView(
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
                ],
              ),
            ),
            if (!isCurrentUserInTop)
              SafeArea(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Align(
                    alignment: .bottomCenter,
                    child: RankRow.user(
                      place: currentUser.rank,
                      username: currentUser.nickname,
                      level: currentUser.level,
                    ),
                  ),
                ),
              ),
          ],
        );
      },
    );
  }
}
