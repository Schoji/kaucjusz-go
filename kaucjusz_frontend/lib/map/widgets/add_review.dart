import 'package:flutter/material.dart';
import 'package:flutter_svg/svg.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/user_avatar.dart';

class AddReview extends StatefulWidget {
  const AddReview({super.key, required this.vendingMachineId});

  final String vendingMachineId;

  @override
  State<AddReview> createState() => _AddReviewState();
}

class _AddReviewState extends State<AddReview> {
  bool sending = false;
  int rating = 0;
  final TextEditingController textController = TextEditingController();
  final db = DatabaseService();

  @override
  void dispose() {
    textController.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    setState(() {
      sending = true;
    });
    String? comment = textController.text.trim();
    if (comment.isEmpty) comment = null;

    try {
      await db.addReview(rating, comment, widget.vendingMachineId);
      if (!mounted) return;
      Navigator.pop(context, true);
    } catch (error) {
      debugPrint(error.toString());
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text("Nie udało się wystawić komentarza")),
      );
      setState(() {
        sending = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    final user = UserService();

    return Scaffold(
      appBar: AppBar(title: Text("Dodaj opinie")),
      body: Padding(
        padding: const EdgeInsets.only(left: 20, bottom: 20, right: 20),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          spacing: 20,
          children: [
            Row(
              spacing: 10,
              children: [
                UserAvatar(
                  radius: 18,
                  photoUrl: UserService().profile?.photoUrl,
                ),
                Expanded(
                  child: Text(
                    user.profile?.nickname ?? "Kaucjusz",
                    style: t.textTheme.titleMedium,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ],
            ),
            SelfRating(
              rating: rating,
              onChanged: (value) => setState(() {
                rating = value;
              }),
            ),
            SizedBox(
              height: 120,
              child: TextField(
                controller: textController,
                maxLines: null,
                expands: true,
                textAlignVertical: TextAlignVertical.top,
                decoration: InputDecoration(
                  hintText: "Opinia (opcjonalne)",
                  alignLabelWithHint: true,
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(4),
                  ),
                ),
              ),
            ),
            Spacer(),
            Padding(
              padding: const EdgeInsets.all(20.0),
              child: SizedBox(
                height: 56,
                width: double.infinity,
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    elevation: 4,
                    shape: RoundedRectangleBorder(borderRadius: .circular(16)),
                  ),
                  onPressed: rating == 0 || sending == true ? null : submit,
                  child: Text("Opublikuj"),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class SelfRating extends StatelessWidget {
  const SelfRating({super.key, required this.rating, required this.onChanged});

  final int rating;
  final ValueChanged<int> onChanged;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        ...List<int>.generate(5, (int index) => index, growable: true).map(
          (number) => IconButton(
            icon: SvgPicture.asset("assets/bottle_alt.svg"),
            selectedIcon: SvgPicture.asset("assets/bottle_alt_filled.svg"),
            isSelected: number < rating,
            onPressed: () {
              onChanged(number + 1);
            },
            style: IconButton.styleFrom(padding: EdgeInsets.zero),
          ),
        ),
      ],
    );
  }
}
