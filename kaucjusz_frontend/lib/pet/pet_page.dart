import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:kaucjusz_go/models/pet_state.dart';
import 'package:kaucjusz_go/pet/widgets/breathing.dart';
import 'package:kaucjusz_go/pet/widgets/floating_container.dart';
import 'package:kaucjusz_go/pet/widgets/kaucjusz_sprites.dart';
import 'package:kaucjusz_go/pet/widgets/stat_tile.dart';
import 'package:kaucjusz_go/service/kaucjusz_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/animations/animated_progress_bar.dart';
import 'package:kaucjusz_go/widgets/animations/cross_fade_image.dart';
import 'package:kaucjusz_go/widgets/animations/error_flash.dart';
import 'package:kaucjusz_go/widgets/animations/gulp.dart';
import 'package:kaucjusz_go/widgets/animations/head_shake.dart';
import 'package:kaucjusz_go/widgets/animations/level_up_pop.dart';
import 'package:kaucjusz_go/widgets/animations/pulse.dart';
import 'package:kaucjusz_go/widgets/animations/wiggle.dart';
import 'package:kaucjusz_go/widgets/green_badge.dart';
import 'package:kaucjusz_go/widgets/wallet_badge.dart';
import 'dart:math';

import 'package:shake/shake.dart';

const _genericError = "Coś poszło nie tak";

class PetPage extends StatefulWidget {
  const PetPage({super.key});

  @override
  State<PetPage> createState() => _PetPageState();
}

class _PetPageState extends State<PetPage> {
  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final paths = KaucjuszSprites.allPaths(KaucjuszService().age);

    for (var path in paths) {
      precacheImage(AssetImage(path), context);
    }
  }

  late final ShakeDetector shake;

  int _playCount = 0;
  int _feedCount = 0;
  int _refuseCount = 0;
  int _noPointsCount = 0;
  int _feedHintCount = 0;

  @override
  void initState() {
    super.initState();
    shake = ShakeDetector.autoStart(
      onPhoneShake: (event) {
        onPlay();
      },
    );
  }

  @override
  void dispose() {
    shake.stopListening();
    super.dispose();
  }

  Future<void> onFeed() async {
    final stateBefore = KaucjuszService().state;
    final result = KaucjuszService().feed();
    if (!identical(KaucjuszService().state, stateBefore)) {
      HapticFeedback.lightImpact();
      setState(() => _feedCount++);
    }

    try {
      final reason = await result;
      if (!mounted) return;

      switch (reason) {
        case null:
          break;
        case RejectedOperationReason.petAlreadyFull:
          setState(() => _refuseCount++);
        case RejectedOperationReason.insufficientPoints:
          setState(() => _noPointsCount++);
          ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(
              content: Text("Za mało punktów. Zeskanuj paragon z kaucjomatu."),
            ),
          );
        case RejectedOperationReason.petAlreadyHappy ||
            RejectedOperationReason.petTooHungry ||
            RejectedOperationReason.sequenceMismatch ||
            RejectedOperationReason.invalidTimestamp:
          ScaffoldMessenger.of(
            context,
          ).showSnackBar(const SnackBar(content: Text(_genericError)));
      }
    } catch (error) {
      if (!mounted) return;
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text("Brak połączenia")));
    }
  }

  Future<void> onPlay() async {
    final stateBefore = KaucjuszService().state;
    final result = KaucjuszService().play();
    if (!identical(KaucjuszService().state, stateBefore)) {
      HapticFeedback.mediumImpact();
      setState(() => _playCount++);
    }

    final reason = await result;
    if (!mounted) return;

    switch (reason) {
      case null:
        break;
      case RejectedOperationReason.petAlreadyHappy:
        setState(() => _refuseCount++);
      case RejectedOperationReason.petTooHungry:
        setState(() {
          _refuseCount++;
          _feedHintCount++;
        });
      case RejectedOperationReason.petAlreadyFull ||
          RejectedOperationReason.insufficientPoints ||
          RejectedOperationReason.sequenceMismatch ||
          RejectedOperationReason.invalidTimestamp:
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(const SnackBar(content: Text(_genericError)));
    }
  }

  Future<void> onRename() async {
    final oldName = KaucjuszService().name;
    final TextEditingController petNameController = TextEditingController(
      text: oldName,
    );

    final newName = await showDialog<String>(
      context: context,
      builder: (context) {
        return AlertDialog(
          title: Text("Zmień nazwę Kaucjusza"),
          content: TextField(
            maxLength: 20,
            autofocus: true,
            controller: petNameController,
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: Text("Anuluj"),
            ),
            TextButton(
              onPressed: () =>
                  Navigator.pop(context, petNameController.text.trim()),
              child: Text("Zastosuj"),
            ),
          ],
        );
      },
    );

    if (newName == oldName || newName == null || newName.isEmpty) {
      return;
    }

    final ok = await KaucjuszService().rename(newName);
    if (!ok) {
      if (!mounted) return;
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text("Nie udało się zmienić nazwy")));
    }

    petNameController.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final pet = KaucjuszService();
    final brightness = Theme.of(context).brightness;
    final ColorFilter bottleFilter = .mode(
      Theme.of(context).colorScheme.onSurfaceVariant,
      .srcIn,
    );
    return ListenableBuilder(
      listenable: Listenable.merge([KaucjuszService(), UserService()]),
      builder: (context, child) {
        return Stack(
          children: [
            Positioned.fill(
              child: SvgPicture.asset(
                fit: BoxFit.cover,
                "assets/${brightness == .light ? "kaucjusz_tlo_light.svg" : "kaucjusz_tlo_dark.svg"}",
              ),
            ),
            SafeArea(
              child: Align(
                alignment: const Alignment(0, -0.3),
                child: DragTarget<PetActionType>(
                  onAcceptWithDetails: (details) => onFeed(),
                  builder: (context, candidateData, rejectedData) {
                    return HeadShake(
                      trigger: _refuseCount,
                      child: Wiggle(
                        trigger: _playCount,
                        child: Gulp(
                          trigger: _feedCount,
                          child: AnimatedScale(
                            scale: candidateData.isNotEmpty ? 1.06 : 1.0,
                            alignment: Alignment.bottomCenter,
                            duration: const Duration(milliseconds: 200),
                            curve: Curves.easeOut,
                            child: Breathing(
                              child: Container(
                                width: 372,
                                height: 372,
                                decoration: BoxDecoration(
                                  borderRadius: .circular(16),
                                ),
                                clipBehavior: .antiAlias,
                                child: CrossFadeImage(
                                  assetPath: KaucjuszSprites.path(
                                    pet.age,
                                    pet.mood,
                                    pet.reaction,
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    );
                  },
                ),
              ),
            ),
            SafeArea(
              child: Padding(
                padding: const EdgeInsets.only(left: 16, right: 16, bottom: 16),
                child: Column(
                  mainAxisAlignment: .spaceBetween,
                  spacing: 8,
                  children: [
                    FloatingContainer(
                      children: [
                        Row(
                          mainAxisAlignment: .spaceBetween,
                          children: [
                            Expanded(
                              child: Row(
                                spacing: 4,
                                crossAxisAlignment: .center,
                                children: [
                                  Flexible(
                                    child: Text(
                                      pet.name,
                                      style: t.textTheme.titleLarge,
                                      maxLines: 1,
                                      overflow: .ellipsis,
                                    ),
                                  ),
                                  IconButton(
                                    padding: .zero,
                                    iconSize: 20,
                                    constraints: BoxConstraints.tightFor(
                                      height: 32,
                                      width: 32,
                                    ),
                                    icon: Icon(Icons.edit_outlined),
                                    onPressed: onRename,
                                    style: IconButton.styleFrom(
                                      tapTargetSize: .shrinkWrap,
                                    ),
                                  ),
                                  LevelUpPop(
                                    level: pet.state?.level,
                                    onLevelUp: HapticFeedback.heavyImpact,
                                    child: GreenBadge(
                                      children: [
                                        Text(
                                          "${pet.level} LVL",
                                          style: t.textTheme.bodyLarge,
                                        ),
                                      ],
                                    ),
                                  ),
                                ],
                              ),
                            ),
                            ErrorFlash(
                              trigger: _noPointsCount,
                              child: WalletBadge(
                                points:
                                    UserService().profile?.currentPoints ?? 0,
                              ),
                            ),
                          ],
                        ),
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 8),
                          child: Row(
                            spacing: 8,
                            children: [
                              Expanded(
                                child: AnimatedProgressBar(
                                  value: pet.xp / pet.xpForNextLevel,
                                  cycle: pet.state?.level,
                                  color: t.colorScheme.onSecondaryContainer,
                                  backgroundColor:
                                      t.colorScheme.secondaryContainer,
                                ),
                              ),
                              Text(
                                "${pet.xp}/${pet.xpForNextLevel} XP",
                                style: t.textTheme.bodyMedium,
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                    FloatingContainer(
                      children: [
                        StatTile(
                          iconTile: Pulse(
                            trigger: _feedHintCount,
                            child: Draggable<PetActionType>(
                              data: PetActionType.feed,
                              feedback: SvgPicture.asset(
                                "assets/rating_bottle_full.svg",
                                height: 92,

                                colorFilter: bottleFilter,
                              ),
                              child: GestureDetector(
                                onTap: onFeed,
                                child: SvgPicture.asset(
                                  "assets/rating_bottle_full.svg",
                                  colorFilter: bottleFilter,
                                ),
                              ),
                            ),
                          ),
                          needTitle: "Najedzenie",
                          progressbarState: pet.fullness,
                          needDescription: "Przeciągnij butelkę na Kaucjusza",
                          needSecondaryText:
                              "-${pet.state?.config.feedCostPoints ?? 0} pkt",
                          iconRotation: -pi / 12,
                        ),
                        Divider(),
                        StatTile(
                          iconTile: GestureDetector(
                            onTap: onPlay,
                            child: Icon(
                              Icons.screen_rotation,
                              size: 50,
                              color: t.colorScheme.onSurfaceVariant,
                            ),
                          ),
                          needTitle: "Zabawa",
                          progressbarState: pet.happiness,
                          needDescription: "Potrząśnij telefonem",
                          needSecondaryText: "Darmowe",
                          iconRotation: 27 * pi / 180,
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
          ],
        );
      },
    );
  }
}
