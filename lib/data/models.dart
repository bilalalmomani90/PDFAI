import 'enums.dart';

class PdfRecord {
  PdfRecord({
    required this.id,
    required this.name,
    required this.sizeBytes,
    required this.status,
    required this.createdAt,
    required this.updatedAt,
    this.pageCount,
    this.detectedLanguage,
    this.docType,
    this.topic,
    this.targetLanguage,
  });

  final String id;
  final String name;
  final int sizeBytes;
  final DocStatus status;
  final int createdAt; // epoch ms
  final int updatedAt; // epoch ms
  final int? pageCount;
  final String? detectedLanguage;
  final String? docType;
  final String? topic;
  final String? targetLanguage;

  Map<String, Object?> toMap() => {
        'id': id,
        'name': name,
        'size_bytes': sizeBytes,
        'page_count': pageCount,
        'detected_language': detectedLanguage,
        'doc_type': docType,
        'topic': topic,
        'target_language': targetLanguage,
        'status': status.name,
        'created_at': createdAt,
        'updated_at': updatedAt,
      };

  factory PdfRecord.fromMap(Map<String, Object?> m) => PdfRecord(
        id: m['id'] as String,
        name: m['name'] as String,
        sizeBytes: m['size_bytes'] as int,
        pageCount: m['page_count'] as int?,
        detectedLanguage: m['detected_language'] as String?,
        docType: m['doc_type'] as String?,
        topic: m['topic'] as String?,
        targetLanguage: m['target_language'] as String?,
        status: enumByName(DocStatus.values, m['status'] as String?, DocStatus.imported),
        createdAt: m['created_at'] as int,
        updatedAt: m['updated_at'] as int,
      );
}

class PageText {
  PageText({
    required this.documentId,
    required this.pageNumber,
    required this.text,
    required this.method,
    this.confidence,
  });

  final String documentId;
  final int pageNumber; // 1-based
  final String text;
  final PageMethod method;
  final double? confidence; // OCR only

  Map<String, Object?> toMap() => {
        'document_id': documentId,
        'page_number': pageNumber,
        'text': text,
        'method': method.name,
        'confidence': confidence,
      };

  factory PageText.fromMap(Map<String, Object?> m) => PageText(
        documentId: m['document_id'] as String,
        pageNumber: m['page_number'] as int,
        text: m['text'] as String,
        method: enumByName(PageMethod.values, m['method'] as String?, PageMethod.direct),
        confidence: (m['confidence'] as num?)?.toDouble(),
      );
}

class StageRecord {
  StageRecord({
    required this.documentId,
    required this.stageKey,
    required this.status,
    required this.progress,
    required this.attempts,
    this.error,
    this.startedAt,
    this.finishedAt,
  });

  final String documentId;
  final String stageKey;
  final StageStatus status;
  final double progress; // 0..1
  final int attempts;
  final String? error;
  final int? startedAt;
  final int? finishedAt;

  factory StageRecord.fromMap(Map<String, Object?> m) => StageRecord(
        documentId: m['document_id'] as String,
        stageKey: m['stage_key'] as String,
        status: enumByName(StageStatus.values, m['status'] as String?, StageStatus.pending),
        progress: (m['progress'] as num).toDouble(),
        attempts: m['attempts'] as int,
        error: m['error'] as String?,
        startedAt: m['started_at'] as int?,
        finishedAt: m['finished_at'] as int?,
      );
}
