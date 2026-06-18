package com.example.csai;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/cs/ai-analysis")
public class AiAnalysisController {

    private final AtomicLong analysisSeq = new AtomicLong(10000);
    private final AtomicLong counselSeq = new AtomicLong(0);
    private final Map<Long, AiAnalysisResponse> store = new ConcurrentHashMap<Long, AiAnalysisResponse>();

    @PostMapping
    public ResponseEntity<AiAnalysisResponse> analyze(@Valid @RequestBody AiAnalysisRequest request) {
        AiAnalysisResponse response = mockAnalyze(request);
        store.put(response.analysisId, response);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/transcribe")
    public ResponseEntity<TranscriptionResponse> transcribe(@RequestParam("file") MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lowerName = filename.toLowerCase(Locale.ROOT);
        String text;

        if (lowerName.endsWith(".txt")) {
            text = new String(file.getBytes(), StandardCharsets.UTF_8);
        } else if (containsAny(lowerName, "pay", "payment", "결제")) {
            text = "고객이 카드 결제 승인 과정에서 오류가 발생해 주문이 정상 접수되었는지 확인을 요청함.";
        } else if (containsAny(lowerName, "return", "refund", "반품", "환불")) {
            text = "고객이 반품 접수 후 환불 처리가 지연되고 있다고 문의하며 빠른 확인을 요청함.";
        } else {
            text = "고객이 주문한 상품의 배송이 지연되어 내일까지 수령 가능한지 문의했고, 지연 시 취소하겠다고 불만을 표시함.";
        }

        TranscriptionResponse response = new TranscriptionResponse();
        response.fileName = filename;
        response.transcript = text;
        response.mockYn = "Y";
        return ResponseEntity.ok(response);
    }

    @PostMapping("/stt")
    public ResponseEntity<TranscriptionResponse> transcribeStt(@RequestParam("file") MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lowerName = filename.toLowerCase(Locale.ROOT);
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        if (lowerName.endsWith(".txt") || lowerName.endsWith(".srt") || lowerName.endsWith(".vtt")) {
            TranscriptionResponse response = new TranscriptionResponse();
            response.fileName = filename;
            response.transcript = new String(file.getBytes(), StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
            response.mockYn = "N";
            return ResponseEntity.ok(response);
        }
        if (contentType.startsWith("audio/") || containsAny(lowerName, ".mp3", ".wav", ".m4a", ".aac", ".ogg", ".webm", ".flac")) {
            TranscriptionResponse response = new TranscriptionResponse();
            response.fileName = filename;
            response.transcript = "";
            response.mockYn = "N";
            response.message = "현재 로컬 MVP에는 실제 STT API가 연결되어 있지 않아 음성 파일 안의 말을 텍스트로 변환할 수 없습니다. .txt, .srt, .vtt 전사 파일을 업로드하거나 STT API를 연결해 주세요.";
            return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(response);
        }
        String text;

        if (lowerName.endsWith(".txt")) {
            text = new String(file.getBytes(), StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
        } else if (containsAny(lowerName, "pay", "payment", "order")) {
            text = "고객이 카드 결제 승인 과정에서 오류가 발생했다고 문의했고, 주문이 정상 접수되었는지 확인을 요청함.";
        } else if (containsAny(lowerName, "return", "refund", "exchange")) {
            text = "고객이 반품 접수 후 환불 처리가 지연되고 있다고 문의했으며 빠른 확인을 요청함.";
        } else if (contentType.startsWith("audio/") || containsAny(lowerName, ".mp3", ".wav", ".m4a", ".aac", ".ogg", ".webm", ".flac")) {
            text = "고객이 주문한 상품의 배송이 지연되고 있다고 문의했으며, 오늘 중 배송 예정일 안내와 빠른 연락을 요청함.";
        } else {
            text = "업로드된 파일을 상담 음성으로 접수했으며, 고객이 배송 지연 상태 확인과 후속 안내를 요청한 것으로 전사됨.";
        }

        TranscriptionResponse response = new TranscriptionResponse();
        response.fileName = filename;
        response.transcript = text;
        response.mockYn = "Y";
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{analysisId}")
    public ResponseEntity<AiAnalysisResponse> get(@PathVariable Long analysisId) {
        AiAnalysisResponse response = store.get(analysisId);
        if (response == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<AiAnalysisResponse>> list(@RequestParam(required = false) String counselId) {
        List<AiAnalysisResponse> result = new ArrayList<AiAnalysisResponse>();
        for (AiAnalysisResponse response : store.values()) {
            if (!StringUtils.hasText(counselId) || counselId.equals(response.counselId)) {
                result.add(response);
            }
        }
        Collections.sort(result, new Comparator<AiAnalysisResponse>() {
            @Override
            public int compare(AiAnalysisResponse o1, AiAnalysisResponse o2) {
                return o2.analysisId.compareTo(o1.analysisId);
            }
        });
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{analysisId}/confirm")
    public ResponseEntity<AiAnalysisResponse> confirm(@PathVariable Long analysisId,
                                                       @RequestBody AiAnalysisConfirmRequest request) {
        AiAnalysisResponse saved = store.get(analysisId);
        if (saved == null) {
            return ResponseEntity.notFound().build();
        }
        if ("전체".equals(request.mainCategory) || "전체".equals(request.subCategory)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        saved.summary = valueOr(saved.summary, request.summary);
        saved.mainCategory = valueOr(saved.mainCategory, request.mainCategory);
        saved.subCategory = valueOr(saved.subCategory, request.subCategory);
        saved.classificationCandidates = buildCandidates(saved.mainCategory, saved.subCategory);
        saved.vocYn = valueOr(saved.vocYn, request.vocYn);
        saved.urgency = valueOr(saved.urgency, request.urgency);
        saved.customerSentiment = valueOr(saved.customerSentiment, request.customerSentiment);
        saved.keywords = request.keywords == null ? saved.keywords : request.keywords;
        saved.recommendedAction = valueOr(saved.recommendedAction, request.recommendedAction);
        saved.draftResult = valueOr(saved.draftResult, request.draftResult);
        saved.confirmYn = "Y";
        return ResponseEntity.ok(saved);
    }

    private AiAnalysisResponse mockAnalyze(AiAnalysisRequest request) {
        String text = request.counselText;
        String category = categoryOf(text);
        boolean complaint = containsAny(text, "불만", "항의", "취소", "지연", "환불", "못 받");
        boolean urgent = containsAny(text, "내일", "오늘", "긴급", "바로", "즉시");

        AiAnalysisResponse response = new AiAnalysisResponse();
        response.analysisId = analysisSeq.incrementAndGet();
        response.counselId = nextCounselId();
        response.customerNo = request.customerNo;
        response.originalText = text;
        response.maskedText = mask(text);
        response.mainCategory = category;
        response.subCategory = subCategoryOf(category, text);
        response.classificationCandidates = buildCandidates(response.mainCategory, response.subCategory);
        response.vocYn = complaint ? "Y" : "N";
        response.urgency = urgent ? "주의" : "일반";
        response.customerSentiment = complaint ? "부정" : "중립";
        response.summary = summaryOf(category, complaint, urgent);
        response.keywords = keywordsOf(category, complaint);
        response.recommendedAction = actionOf(category, urgent);
        response.draftResult = draftOf(category, urgent);
        response.aiModel = "mock-claude-local";
        response.aiStatus = "SUCCESS";
        response.confirmYn = "N";
        return response;
    }

    private String nextCounselId() {
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmssSSS").format(new Date());
        return "CS" + timestamp + String.format("%04d", counselSeq.incrementAndGet());
    }

    private String mask(String text) {
        if (text == null) {
            return "";
        }
        return text
                .replaceAll("(01[016789])[-.\\s]?(\\d{3,4})[-.\\s]?(\\d{4})", "$1-****-$3")
                .replaceAll("([A-Za-z0-9._%+-]{2})[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})", "$1***$2")
                .replaceAll("((고객명|성명|이름)[:\\s]*)([가-힣]{2,4}|[A-Za-z]{2,30})", "$1***");
    }

    private String categoryOf(String text) {
        if (containsAny(text, "파손", "손상", "깨짐", "불량", "하자", "훼손")) return "취소/교환/반품";
        if (containsAny(text, "주문 취소", "교환", "반품", "환불")) return "취소/교환/반품";
        if (containsAny(text, "배송", "출고", "택배", "수령", "지연", "오배송", "배송지")) return "배송";
        if (containsAny(text, "결제", "카드", "입금", "승인", "주문", "결제수단")) return "주문/결제";
        if (containsAny(text, "취소")) return "취소/교환/반품";
        if (containsAny(text, "회원", "로그인", "비밀번호")) return "회원";
        if (containsAny(text, "쿠폰", "할인", "프로모션")) return "쿠폰/프로모션";
        if (containsAny(text, "상품", "재고", "사이즈")) return "상품문의";
        return "기타";
    }

    private String subCategoryOf(String category, String text) {
        if ("주문/결제".equals(category)) {
            if (containsAny(text, "오류", "실패", "승인")) return "결제 오류/실패";
            if (containsAny(text, "입금", "무통장")) return "입금 확인 요청";
            return "결제 수단 변경";
        }
        if ("배송".equals(category)) {
            if (containsAny(text, "지연", "출발", "늦")) return "배송 지연";
            if (containsAny(text, "배송지", "오배송", "주소")) return "배송지 변경/오배송";
            return "배송 조회";
        }
        if ("취소/교환/반품".equals(category)) {
            if (containsAny(text, "파손", "손상", "깨짐", "불량", "하자", "훼손", "교환")) return "교환 접수";
            if (containsAny(text, "반품")) return "반품 접수";
            if (containsAny(text, "환불")) return "환불 지연/확인";
            return "주문 취소";
        }
        if ("회원".equals(category)) return containsAny(text, "로그인", "비밀번호") ? "로그인/비밀번호" : "회원정보 변경";
        if ("쿠폰/프로모션".equals(category)) return containsAny(text, "오류", "적용") ? "쿠폰 적용 오류" : "프로모션 문의";
        if ("상품문의".equals(category)) return containsAny(text, "재고", "입고") ? "재고/입고 문의" : "상품 정보 문의";
        return "일반 문의";
    }

    private List<ClassificationCandidate> buildCandidates(String mainCategory, String subCategory) {
        List<ClassificationCandidate> candidates = new ArrayList<ClassificationCandidate>();
        candidates.add(new ClassificationCandidate(1, mainCategory, subCategory, "AI 1순위 추천"));

        if ("취소/교환/반품".equals(mainCategory)) {
            candidates.add(new ClassificationCandidate(2, "배송", "배송 조회", "배송 중 파손 또는 수령 이후 문의 가능성"));
            candidates.add(new ClassificationCandidate(3, "상품문의", "상품 정보 문의", "상품 상태 관련 문의 가능성"));
            return candidates;
        }

        if (!"배송".equals(mainCategory)) {
            candidates.add(new ClassificationCandidate(2, "배송", "배송 조회", "배송성 문의 가능성"));
        } else {
            candidates.add(new ClassificationCandidate(2, "취소/교환/반품", "주문 취소", "배송 지연 후 취소 가능성"));
        }

        if (!"주문/결제".equals(mainCategory)) {
            candidates.add(new ClassificationCandidate(3, "주문/결제", "결제 오류/실패", "주문/결제 확인 가능성"));
        } else {
            candidates.add(new ClassificationCandidate(3, "기타", "일반 문의", "분류 불명 시 기본값"));
        }

        return candidates;
    }

    private String summaryOf(String category, boolean complaint, boolean urgent) {
        if ("배송".equals(category)) {
            return "고객은 주문 상품의 배송 또는 출고 지연 상태를 문의했으며"
                    + (urgent ? " 희망 수령기한이 임박해 빠른 확인을 요청했다." : " 배송 예정일 안내를 요청했다.")
                    + (complaint ? " 지연 시 취소 가능성을 언급하며 불만을 표시했다." : "");
        }
        return "고객 문의 내용을 확인했으며 상담원의 후속 안내가 필요하다.";
    }

    private List<String> keywordsOf(String category, boolean complaint) {
        if ("배송".equals(category)) {
            return complaint
                    ? Arrays.asList("배송지연", "출고확인", "불만", "취소가능성")
                    : Arrays.asList("배송문의", "출고확인");
        }
        return Arrays.asList(category, "상담확인");
    }

    private String actionOf(String category, boolean urgent) {
        if ("배송".equals(category)) {
            return urgent
                    ? "물류센터 출고 상태와 배송 예정일을 우선 확인한 뒤 고객에게 수령 가능 일정을 재안내"
                    : "출고 및 배송 진행 상태 확인 후 고객에게 배송 예정일 안내";
        }
        return "상담 내용을 확인하고 필요한 후속 조치를 안내";
    }

    private String draftOf(String category, boolean urgent) {
        if ("배송".equals(category)) {
            return urgent
                    ? "배송 지연 문의 건으로 물류센터 출고 상태 확인 후 고객에게 수령 예정일을 재안내 예정"
                    : "배송 상태 확인 후 고객에게 배송 예정일을 안내 예정";
        }
        return "문의 내용 확인 후 고객에게 후속 안내 예정";
    }

    private boolean containsAny(String text, String... tokens) {
        if (text == null) return false;
        for (String token : tokens) {
            if (text.contains(token)) return true;
        }
        return false;
    }

    private String valueOr(String current, String next) {
        return StringUtils.hasText(next) ? next : current;
    }

    public static class AiAnalysisRequest {
        public String customerNo;
        @NotBlank(message = "counselText is required")
        public String counselText;
    }

    public static class AiAnalysisConfirmRequest {
        public String summary;
        public String mainCategory;
        public String subCategory;
        public Integer selectedClassificationIndex;
        public String vocYn;
        public String urgency;
        public String customerSentiment;
        public List<String> keywords;
        public String recommendedAction;
        public String draftResult;
    }

    public static class AiAnalysisResponse {
        public Long analysisId;
        public String counselId;
        public String customerNo;
        public String originalText;
        public String maskedText;
        public String summary;
        public String mainCategory;
        public String subCategory;
        public List<ClassificationCandidate> classificationCandidates;
        public String vocYn;
        public String urgency;
        public String customerSentiment;
        public List<String> keywords;
        public String recommendedAction;
        public String draftResult;
        public String aiModel;
        public String aiStatus;
        public String confirmYn;
    }

    public static class ClassificationCandidate {
        public Integer index;
        public String mainCategory;
        public String subCategory;
        public String reason;

        public ClassificationCandidate(Integer index, String mainCategory, String subCategory, String reason) {
            this.index = index;
            this.mainCategory = mainCategory;
            this.subCategory = subCategory;
            this.reason = reason;
        }
    }

    public static class TranscriptionResponse {
        public String fileName;
        public String transcript;
        public String mockYn;
        public String message;
    }
}
