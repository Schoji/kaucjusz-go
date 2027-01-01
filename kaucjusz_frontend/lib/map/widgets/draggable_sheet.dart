import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:kaucjusz_go/map/machine_info.dart';
import 'package:kaucjusz_go/map/map_page.dart';
import 'package:kaucjusz_go/map/widgets/add_review.dart';
import 'package:kaucjusz_go/map/widgets/rating_builder.dart';
import 'package:kaucjusz_go/models/reviews.dart';
import 'package:kaucjusz_go/models/vending_machine.dart';
import 'package:kaucjusz_go/models/vending_machine_details.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';
import 'package:kaucjusz_go/map/widgets/drag_handle.dart';
import 'dart:io';

import 'package:latlong2/latlong.dart';
import 'package:url_launcher/url_launcher.dart';

const double handleHeight = 48;

class DraggableSheet extends StatefulWidget {
  const DraggableSheet({
    super.key,
    required this.sheetController,
    this.vendingMachine,
    this.detailsFuture,
    this.reviewsFuture,
    this.onPeekSizeChanged,
    this.onReviewAdded,
    this.userPosition,
  });

  final DraggableScrollableController sheetController;
  final VendingMachine? vendingMachine;
  final Future<VendingMachineDetails>? detailsFuture;
  final Future<Reviews>? reviewsFuture;
  final ValueChanged<double>? onPeekSizeChanged;
  final VoidCallback? onReviewAdded;
  final LatLng? userPosition;

  @override
  State<DraggableSheet> createState() => _DraggableSheetState();
}

class _DraggableSheetState extends State<DraggableSheet> {
  double maxHeight = 0;
  double newPeekSize = 0.35;
  final headerKey = GlobalKey();
  @override
  Widget build(BuildContext context) {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      final box = headerKey.currentContext?.findRenderObject() as RenderBox?;
      final h = box?.size.height;

      if (h == null) return;
      final fraction = (h + handleHeight) / maxHeight;

      if (newPeekSize != fraction) {
        setState(() {
          newPeekSize = fraction;
        });
        widget.onPeekSizeChanged?.call(fraction);
      }
    });
    final t = Theme.of(context);
    final machine = widget.vendingMachine;
    final bottomInset = MediaQuery.viewPaddingOf(context).bottom;
    return LayoutBuilder(
      builder: (context, constraints) {
        maxHeight = constraints.maxHeight;
        final peek = newPeekSize.clamp(0.0, maxSize);
        return DraggableScrollableSheet(
          initialChildSize: 0,
          minChildSize: 0.0,
          maxChildSize: maxSize,
          snap: true,
          controller: widget.sheetController,
          snapAnimationDuration: Duration(milliseconds: 150),

          snapSizes: [peek],
          builder: (context, scrollController) {
            return Material(
              elevation: 1,
              clipBehavior: Clip.antiAlias,
              color: t.colorScheme.surfaceContainerLow,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.only(
                  topLeft: Radius.circular(28),
                  topRight: Radius.circular(28),
                ),
              ),
              child: CustomScrollView(
                controller: scrollController,
                slivers: [
                  PinnedHeaderSliver(
                    child: ColoredBox(
                      color: t.colorScheme.surfaceContainerLow,
                      child: DragHandle(),
                    ),
                  ),
                  SliverToBoxAdapter(
                    child: Column(
                      children: [
                        ListenableBuilder(
                          listenable: widget.sheetController,
                          builder: (context, child) {
                            if (widget.sheetController.isAttached) {
                              final progress =
                                  ((widget.sheetController.size - newPeekSize) /
                                          (maxSize - newPeekSize))
                                      .clamp(0.0, 1.0);
                              return ShaderMask(
                                blendMode: BlendMode.dstIn,
                                shaderCallback: (Rect bounds) {
                                  return LinearGradient(
                                    begin: Alignment.topCenter,
                                    end: Alignment.bottomCenter,
                                    stops: [0.9, 1.0],
                                    colors: <Color>[
                                      Colors.black,
                                      Colors.transparent,
                                    ],
                                  ).createShader(bounds);
                                },
                                child: Opacity(
                                  opacity: progress,
                                  child: ClipRect(
                                    child: Align(
                                      alignment: Alignment.bottomCenter,
                                      heightFactor: progress,
                                      child: Image.asset(
                                        "assets/mock_machine.png",
                                        fit: BoxFit.cover,
                                      ),
                                    ),
                                  ),
                                ),
                              );
                            }
                            return Container();
                          },
                        ),
                        if (machine != null)
                          Padding(
                            padding: const EdgeInsets.symmetric(horizontal: 16),
                            child: Column(
                              spacing: 16,
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                Padding(
                                  padding: EdgeInsets.only(
                                    bottom: bottomInset + 16,
                                  ),
                                  key: headerKey,
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.stretch,
                                    spacing: 16,
                                    children: [
                                      Column(
                                        crossAxisAlignment:
                                            CrossAxisAlignment.start,
                                        spacing: 8,
                                        children: [
                                          Text(
                                            "Kaucjomat ${machine.name}",
                                            style: t
                                                .textTheme
                                                .headlineMediumEmphasized,
                                          ),
                                          FutureBuilder(
                                            future: widget.detailsFuture,
                                            builder: (context, snapshot) {
                                              final details = snapshot.data;
                                              return Text(
                                                [
                                                  machine.address,
                                                  formatDistance(
                                                    distanceToMachine(
                                                      machine,
                                                      widget.userPosition,
                                                    ),
                                                  ),
                                                  if (details != null)
                                                    openingHoursLabel(
                                                      details.openingHours,
                                                      DateTime.now(),
                                                    ),
                                                ].join(" • "),
                                                style: t.textTheme.labelLarge,
                                              );
                                            },
                                          ),
                                        ],
                                      ),
                                      FutureBuilder(
                                        future: widget.detailsFuture,
                                        builder: (context, snapshot) {
                                          final rating =
                                              snapshot.data?.averageRating ??
                                              machine.averageRating;
                                          final reviewsCount =
                                              snapshot.data?.reviewsCount ??
                                              machine.reviewsCount;
                                          if (rating > 0.0) {
                                            return Padding(
                                              padding: const EdgeInsets.all(
                                                8.0,
                                              ),
                                              child: Row(
                                                spacing: 8,
                                                children: [
                                                  Text(
                                                    rating.toStringAsFixed(1),
                                                    style: t
                                                        .textTheme
                                                        .displayMediumEmphasized,
                                                  ),

                                                  Column(
                                                    crossAxisAlignment:
                                                        CrossAxisAlignment
                                                            .start,
                                                    children: [
                                                      RatingBuilder(
                                                        rating: rating,
                                                      ),
                                                      Text(
                                                        "$reviewsCount opinie",
                                                        style: t
                                                            .textTheme
                                                            .labelMedium,
                                                      ),
                                                    ],
                                                  ),
                                                ],
                                              ),
                                            );
                                          }
                                          return Container();
                                        },
                                      ),

                                      Wrap(
                                        spacing: 10,
                                        runSpacing: 4,
                                        children: [
                                          FilledButton.icon(
                                            onPressed: () async {
                                              Uri uri;
                                              if (Platform.isIOS) {
                                                uri = Uri.parse(
                                                  "https://maps.apple.com/?daddr=${machine.latitude},${machine.longitude}",
                                                );
                                              } else {
                                                uri = Uri.parse(
                                                  "https://www.google.com/maps/dir/?api=1&destination=${machine.latitude},${machine.longitude}",
                                                );
                                              }

                                              try {
                                                final opened = await launchUrl(
                                                  uri,
                                                  mode: .externalApplication,
                                                );
                                                if (!opened) {
                                                  throw Exception(
                                                    "Nie można otworzyć aplikacji map",
                                                  );
                                                }
                                              } catch (error) {
                                                if (!context.mounted) return;
                                                ScaffoldMessenger.of(
                                                  context,
                                                ).showSnackBar(
                                                  SnackBar(
                                                    content: Text(
                                                      "Nie udało się nawigować do Kaucjomatu",
                                                    ),
                                                  ),
                                                );
                                                debugPrint(error.toString());
                                              }
                                            },
                                            icon: Icon(Icons.navigation),
                                            label: Text("Nawiguj"),
                                            style: FilledButton.styleFrom(
                                              shape: RoundedRectangleBorder(
                                                borderRadius:
                                                    BorderRadiusGeometry.circular(
                                                      12,
                                                    ),
                                              ),
                                            ),
                                          ),
                                          FilledButton.icon(
                                            onPressed: () async {
                                              final result =
                                                  await Navigator.push(
                                                    context,
                                                    MaterialPageRoute<bool>(
                                                      builder: (context) =>
                                                          AddReview(
                                                            vendingMachineId:
                                                                machine.id,
                                                          ),
                                                    ),
                                                  );
                                              if (result == true) {
                                                widget.onReviewAdded?.call();
                                              }
                                            },

                                            icon: Icon(Icons.edit),
                                            label: Text("Dodaj opinię"),
                                            style: FilledButton.styleFrom(
                                              shape: RoundedRectangleBorder(
                                                borderRadius:
                                                    BorderRadiusGeometry.circular(
                                                      12,
                                                    ),
                                              ),
                                            ),
                                          ),
                                        ],
                                      ),
                                    ],
                                  ),
                                ),
                                FutureBuilder(
                                  future: widget.reviewsFuture,
                                  builder: (context, asyncSnapshot) {
                                    if (asyncSnapshot.connectionState ==
                                        ConnectionState.waiting) {
                                      return CircularProgressIndicator();
                                    }

                                    final reviewsData = asyncSnapshot.data;
                                    if (asyncSnapshot.hasError ||
                                        reviewsData == null) {
                                      return Padding(
                                        padding: const EdgeInsets.only(
                                          bottom: 20,
                                        ),
                                        child: Column(
                                          spacing: 4,
                                          children: [
                                            Text(
                                              "Nie udało się pobrać opinii",
                                              style: t.textTheme.titleMedium,
                                              textAlign: TextAlign.center,
                                            ),
                                            TextButton(
                                              onPressed: widget.onReviewAdded,
                                              child: const Text(
                                                "Spróbuj ponownie",
                                              ),
                                            ),
                                          ],
                                        ),
                                      );
                                    }

                                    final reviews = reviewsData.items;

                                    if (reviews.isEmpty) {
                                      return Padding(
                                        padding: const EdgeInsets.only(
                                          bottom: 20,
                                        ),
                                        child: Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.center,
                                          spacing: 4,
                                          children: [
                                            SvgPicture.asset(
                                              "assets/shrug_bottle_light.svg",
                                            ),
                                            Text(
                                              "Ten kaucjomat nie ma jeszcze żadnej opinii",
                                              style: t.textTheme.titleMedium,
                                            ),
                                            Text(
                                              "Bądź pierwszą osobą, która podzieli się swoją opinią i pomoże innym!",
                                              style: t.textTheme.bodyMedium,
                                              textAlign: TextAlign.center,
                                            ),
                                          ],
                                        ),
                                      );
                                    }

                                    return Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.stretch,
                                      spacing: 16,
                                      children: [
                                        Column(
                                          crossAxisAlignment:
                                              CrossAxisAlignment.start,
                                          children: [
                                            Divider(),
                                            Text(
                                              "Opinie",
                                              style: t
                                                  .textTheme
                                                  .titleMediumEmphasized,
                                            ),
                                          ],
                                        ),
                                        Padding(
                                          padding: const EdgeInsets.only(
                                            bottom: 20,
                                          ),
                                          child: Column(
                                            spacing: 20,
                                            children: [
                                              ...reviews.map(
                                                (review) => UserReview(
                                                  review: Review(
                                                    id: review.id,
                                                    rating: review.rating,
                                                    user: review.user,
                                                    createdAt: review.createdAt,
                                                    comment: review.comment,
                                                  ),
                                                ),
                                              ),
                                            ],
                                          ),
                                        ),
                                      ],
                                    );
                                  },
                                ),
                              ],
                            ),
                          ),
                      ],
                    ),
                  ),
                ],
              ),
            );
          },
        );
      },
    );
  }
}

String _formatReviewDate(DateTime createdAt) {
  final diff = DateTime.now().difference(createdAt);

  if (diff.inMinutes < 1) return "przed chwilą";
  if (diff.inHours < 1) return "${diff.inMinutes} min temu";
  if (diff.inDays < 1) return "${diff.inHours} godz. temu";
  if (diff.inDays == 1) return "wczoraj";
  if (diff.inDays < 7) return "${diff.inDays} dni temu";

  final local = createdAt.toLocal();
  final day = local.day.toString().padLeft(2, '0');
  final month = local.month.toString().padLeft(2, '0');
  return "$day.$month.${local.year}";
}

class UserReview extends StatelessWidget {
  const UserReview({super.key, required this.review});

  final Review review;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      spacing: 8,
      children: [
        CircleAvatar(
          backgroundColor: t.colorScheme.primaryContainer,
          foregroundColor: t.colorScheme.onPrimaryContainer,
          child: Icon(Icons.person_outline),
        ),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 8,
            children: [
              Row(
                spacing: 8,
                children: [
                  Expanded(
                    child: Text(
                      review.user,
                      style: t.textTheme.labelLarge,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  Text(
                    _formatReviewDate(review.createdAt),
                    style: t.textTheme.labelMedium,
                  ),
                ],
              ),
              RatingBuilder.small(rating: review.rating),
              if (review.comment != null) Text(review.comment!),
            ],
          ),
        ),
      ],
    );
  }
}
