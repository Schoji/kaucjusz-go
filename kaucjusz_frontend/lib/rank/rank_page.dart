import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:kaucjusz_go/rank/widgets/podium_place.dart';
import 'package:kaucjusz_go/rank/widgets/rank_row.dart';
import 'package:kaucjusz_go/rank/widgets/rank_type_switch.dart';
import 'package:kaucjusz_go/widgets/green_badge.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';

enum RankType { local, global }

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

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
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
                  });
                },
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
                            PodiumPlace(
                              username: "Janusz M",
                              userLevel: 67,
                              place: 2,
                            ),
                            PodiumPlace(
                              username: "Patryk P",
                              userLevel: 69,
                              place: 1,
                            ),
                            PodiumPlace(
                              username: "Henryk P",
                              userLevel: 21,
                              place: 3,
                            ),
                          ],
                        ),
                      ),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                      RankRow(place: 1, username: "Dziad trans", level: 56),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
        SafeArea(
          child: Padding(
            padding: const EdgeInsets.all(20),
            child: Align(
              alignment: .bottomCenter,
              child: RankRow.user(
                place: 67,
                username: "Tromboner69",
                level: 21,
              ),
            ),
          ),
        ),
      ],
    );
  }
}
