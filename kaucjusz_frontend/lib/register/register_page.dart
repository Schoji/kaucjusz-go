import 'package:flutter/material.dart';
import 'package:flutter_svg/svg.dart';
import 'package:kaucjusz_go/service/database_service.dart';
import 'package:kaucjusz_go/service/user_service.dart';
import 'package:kaucjusz_go/widgets/theme_extensions.dart';

const List<String> voivodeships = [
  "Dolnośląskie",
  "Kujawsko-pomorskie",
  "Lubelskie",
  "Lubuskie",
  "Łódzkie",
  "Małopolskie",
  "Mazowieckie",
  "Opolskie",
  "Podkarpackie",
  "Podlaskie",
  "Pomorskie",
  "Śląskie",
  "Świętokrzyskie",
  "Warmińsko-mazurskie",
  "Wielkopolskie",
  "Zachodniopomorskie",
];

class RegisterPage extends StatefulWidget {
  const RegisterPage({super.key, required this.onRegistered});

  final VoidCallback onRegistered;

  @override
  State<RegisterPage> createState() => _RegisterPageState();
}

class _RegisterPageState extends State<RegisterPage> {
  final TextEditingController nicknameController = TextEditingController();
  String? _region;
  bool _submitting = false;
  final _formKey = GlobalKey<FormState>();

  @override
  void initState() {
    nicknameController.text =
        UserService().firebaseUser.displayName ?? "Nazwa użytkownika";
    super.initState();
  }

  @override
  void dispose() {
    nicknameController.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;

    final region = _region;
    if (region == null) return;
    setState(() => _submitting = true);

    try {
      await UserService().register(nicknameController.text.trim(), region);
      if (!mounted) return;
      widget.onRegistered();
    } on UserAlreadyExistsException {
      if (!mounted) return;
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text("Użytkownik już istnieje")));
    } catch (error) {
      debugPrint(error.toString());
      if (!mounted) return;
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text("Wystąpił błąd")));
    } finally {
      if (mounted) {
        setState(() => _submitting = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context);
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: .symmetric(vertical: 10, horizontal: 20),
          child: Center(
            child: Form(
              key: _formKey,
              child: Column(
                spacing: 26,
                children: [
                  Column(
                    spacing: 10,
                    children: [
                      SvgPicture.asset("assets/welcoming.svg", width: 100),
                      Text(
                        "Jeszcze dwie rzeczy",
                        style: t.textTheme.headlineMediumEmphasized,
                        textAlign: .center,
                      ),
                      Text(
                        "Nick i województwo pokażemy w rankingu.",
                        style: t.textTheme.titleMedium,
                        textAlign: .center,
                      ),
                    ],
                  ),
                  Column(
                    crossAxisAlignment: .start,
                    spacing: 10,
                    children: [
                      Text(
                        "Nickname",
                        style: t.textTheme.titleMediumEmphasized,
                      ),
                      TextFormField(
                        validator: (value) {
                          final text = value?.trim();

                          if (text == null) {
                            return "Podaj poprawny nick";
                          }

                          if (text.length < 3) {
                            return "Nick musi mieć co najmniej 3 znaki";
                          }
                          if (text.length > 20) {
                            return "Nick może mieć najwyżej 20 znaków";
                          }

                          return null;
                        },
                        autovalidateMode: .onUserInteraction,
                        controller: nicknameController,
                        decoration: InputDecoration(
                          border: OutlineInputBorder(),
                        ),
                      ),
                    ],
                  ),
                  Expanded(
                    child: Column(
                      spacing: 10,
                      crossAxisAlignment: .start,
                      children: [
                        Text("Województwo", style: t.textTheme.titleMedium),
                        Expanded(
                          child: ShaderMask(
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
                            child: ClipRRect(
                              clipBehavior: .antiAlias,
                              borderRadius: BorderRadiusGeometry.only(
                                topLeft: .circular(24),
                                topRight: .circular(24),
                              ),
                              child: ListView.separated(
                                itemBuilder: (context, index) {
                                  final selected =
                                      voivodeships[index] == _region;
                                  return Material(
                                    borderRadius: .circular(4),
                                    color: selected
                                        ? t.colorScheme.secondaryContainer
                                        : t.colorScheme.surfaceContainer,
                                    child: ListTile(
                                      title: Text(
                                        voivodeships[index],
                                        style:
                                            t.textTheme.titleMediumEmphasized,
                                      ),
                                      trailing: selected
                                          ? Icon(Icons.check)
                                          : null,
                                      onTap: () {
                                        setState(
                                          () => _region = voivodeships[index],
                                        );
                                      },
                                    ),
                                  );
                                },
                                separatorBuilder: (context, index) {
                                  return SizedBox(height: 2);
                                },
                                itemCount: voivodeships.length,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  SizedBox(
                    width: double.infinity,
                    height: 56,
                    child: FilledButton(
                      style: FilledButton.styleFrom(
                        shape: RoundedRectangleBorder(
                          borderRadius: .circular(16),
                        ),
                      ),
                      onPressed: _region != null && _submitting == false
                          ? _submit
                          : null,
                      child: Text(
                        "Kontynuuj",
                        style: t.textTheme.titleMedium?.copyWith(
                          color: t.colorScheme.onPrimary,
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
