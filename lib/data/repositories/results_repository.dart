import 'dart:convert';
import 'package:sqflite/sqflite.dart';
import '../app_database.dart';

/// One row per (document, result_key), e.g. 'summary', 'translation', 'quiz'.
/// Content is any JSON-encodable value. Reading never re-runs processing.
class ResultsRepository {
  ResultsRepository(this._d);
  final AppDatabase _d;
  Database get _db => _d.db;

  Future<void> save(String documentId, String resultKey, Object content) =>
      _db.insert(
        'results',
        {
          'document_id': documentId,
          'result_key': resultKey,
          'content': jsonEncode(content),
          'created_at': DateTime.now().millisecondsSinceEpoch,
        },
        conflictAlgorithm: ConflictAlgorithm.replace,
      );

  Future<Object?> get(String documentId, String resultKey) async {
    final rows = await _db.query('results',
        columns: ['content'],
        where: 'document_id = ? AND result_key = ?',
        whereArgs: [documentId, resultKey],
        limit: 1);
    if (rows.isEmpty) return null;
    return jsonDecode(rows.first['content'] as String);
  }

  Future<Set<String>> keys(String documentId) async {
    final rows = await _db.query('results',
        columns: ['result_key'], where: 'document_id = ?', whereArgs: [documentId]);
    return rows.map((r) => r['result_key'] as String).toSet();
  }
}
