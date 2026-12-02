import 'app_database.dart';
import 'file_store.dart';
import 'library_service.dart';
import 'repositories/documents_repository.dart';
import 'repositories/pipeline_repository.dart';
import 'repositories/results_repository.dart';
import 'repositories/settings_repository.dart';

/// Single access point to the data layer.
class AppServices {
  AppServices._({
    required this.database,
    required this.documents,
    required this.pipeline,
    required this.results,
    required this.settings,
    required this.library,
  });

  final AppDatabase database;
  final DocumentsRepository documents;
  final PipelineRepository pipeline;
  final ResultsRepository results;
  final SettingsRepository settings;
  final LibraryService library;

  static Future<AppServices> init() async {
    final db = await AppDatabase.open();
    final files = await FileStore.create();
    final documents = DocumentsRepository(db);
    return AppServices._(
      database: db,
      documents: documents,
      pipeline: PipelineRepository(db),
      results: ResultsRepository(db),
      settings: SettingsRepository(db),
      library: LibraryService(documents, files),
    );
  }
}
