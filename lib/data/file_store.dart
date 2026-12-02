import 'dart:io';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';

/// Keeps a private copy of each imported PDF so the original can move or
/// disappear. The path is derived from the document id (never stored).
class FileStore {
  FileStore(this.baseDir);
  final Directory baseDir;

  static Future<FileStore> create() async {
    final docs = await getApplicationDocumentsDirectory();
    final dir = Directory(p.join(docs.path, 'pdfs'));
    await dir.create(recursive: true);
    return FileStore(dir);
  }

  String pathFor(String id) => p.join(baseDir.path, '$id.pdf');

  Future<File> importFile(File source, String id) => source.copy(pathFor(id));

  Future<void> delete(String id) async {
    final f = File(pathFor(id));
    if (await f.exists()) await f.delete();
  }
}
