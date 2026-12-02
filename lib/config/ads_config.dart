/// Start.io configuration. NO real or fake IDs here.
/// The owner fills these in from the Start.io portal later.
/// The App ID is also required in AndroidManifest.xml (added in the ads stage).
class AdsConfig {
  AdsConfig._();

  static const String startIoAppId = ''; // TODO: from portal.start.io
  static const String rewardedPlacementId = ''; // TODO: if a placement is used

  static bool get isConfigured => startIoAppId.isNotEmpty;
}
