import 'dart:async';
import 'package:flutter/material.dart';
import '../../data/repositories/settings_repository.dart';

/// Holds the current locale and persists the choice.
class LocaleController extends ValueNotifier<Locale> {
  LocaleController(this._settings, String? savedCode)
      : super(Locale(savedCode == 'en' ? 'en' : 'ar'));

  final SettingsRepository _settings;

  void toggle() {
    value = value.languageCode == 'ar' ? const Locale('en') : const Locale('ar');
    unawaited(_settings.set(SettingsKeys.locale, value.languageCode));
  }
}
