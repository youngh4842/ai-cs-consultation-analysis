const $ = (id) => document.getElementById(id);

const state = {
  currentAnalysisId: null,
  selectedClassificationIndex: null,
  transcribedFileKey: null
};

const categoryOptions = {
  "전체": ["전체"],
  "주문/결제": ["결제 수단 변경", "결제 오류/실패", "입금 확인 요청"],
  "배송": ["배송 조회", "배송 지연", "배송지 변경/오배송"],
  "취소/교환/반품": ["주문 취소", "교환 접수", "반품 접수", "환불 지연/확인"],
  "회원": ["회원정보 변경", "로그인/비밀번호", "탈퇴/휴면"],
  "쿠폰/프로모션": ["쿠폰 적용 오류", "프로모션 문의", "할인 혜택 확인"],
  "상품문의": ["상품 정보 문의", "재고/입고 문의", "옵션/사이즈 문의"],
  "기타": ["일반 문의", "기타 요청"]
};

const fields = {
  apiCustomerNo: $("apiCustomerNo"),
  apiCounselText: $("apiCounselText"),
  voiceFile: $("voiceFile"),
  customerNo: $("customerNo"),
  counselText: $("counselText"),
  vocYn: $("vocYn"),
  urgency: $("urgency"),
  customerSentiment: $("customerSentiment"),
  keywords: $("keywords"),
  summary: $("summary"),
  recommendedAction: $("recommendedAction"),
  draftResult: $("draftResult")
};

function toast(message) {
  $("alertMessage").textContent = message;
  $("alertOverlay").hidden = false;
  $("alertOkBtn").focus();
}

function closeAlert() {
  $("alertOverlay").hidden = true;
}

async function requestJson(url, options = {}) {
  const response = await fetch(url, {
    headers: { "Content-Type": "application/json" },
    ...options
  });
  const text = await response.text();
  const data = text ? JSON.parse(text) : null;
  if (!response.ok) {
    throw new Error(data?.message || "요청 처리에 실패했습니다.");
  }
  return data;
}

function normalizeCategory(mainCategory, subCategory) {
  const main = categoryOptions[mainCategory] ? mainCategory : "기타";
  const options = categoryOptions[main];
  const sub = options.includes(subCategory) ? subCategory : options[0];
  return { mainCategory: main, subCategory: sub };
}

function fill(data) {
  state.currentAnalysisId = data.analysisId;
  fields.customerNo.value = data.customerNo || "";
  fields.counselText.value = data.originalText || "";
  renderClassificationCandidates(data.classificationCandidates, data.mainCategory, data.subCategory);
  fields.vocYn.value = data.vocYn || "N";
  fields.urgency.value = ["일반", "주의", "긴급"].includes(data.urgency) ? data.urgency : "일반";
  fields.customerSentiment.value = ["긍정", "중립", "부정"].includes(data.customerSentiment) ? data.customerSentiment : "중립";
  fields.keywords.value = (data.keywords || []).join(", ");
  fields.summary.value = data.summary || "";
  fields.recommendedAction.value = data.recommendedAction || "";
  fields.draftResult.value = data.draftResult || "";
  $("analysisMeta").textContent = `추천 완료 · ${data.mainCategory || "-"} · 확정 ${data.confirmYn || "N"}`;
  $("analysisMeta").classList.add("ready");
  $("confirmBtn").disabled = false;
}

async function analyze() {
  if (!fields.counselText.value.trim()) {
    toast("상담 원문을 먼저 세팅해 주세요.");
    return;
  }

  $("analyzeBtn").disabled = true;
  $("analyzeBtn").textContent = "분석 중";
  try {
    const data = await requestJson("/api/cs/ai-analysis", {
      method: "POST",
      body: JSON.stringify({
        customerNo: fields.customerNo.value.trim(),
        counselText: fields.counselText.value.trim()
      })
    });
    fill(data);
    await loadHistory();
    toast("AI 추천 결과가 생성되었습니다.");
  } catch (error) {
    toast(error.message);
  } finally {
    $("analyzeBtn").disabled = false;
    $("analyzeBtn").textContent = "AI 분석 요청";
  }
}

function getSelectedVoiceFileKey() {
  const file = fields.voiceFile.files && fields.voiceFile.files[0];
  return file ? `${file.name}:${file.size}:${file.lastModified}` : null;
}

async function sendApiPayload() {
  const fileKey = getSelectedVoiceFileKey();
  if (fileKey && state.transcribedFileKey !== fileKey) {
    const transcribed = await transcribeSelectedFile();
    if (!transcribed) {
      return;
    }
  }

  const customerNo = fields.apiCustomerNo.value.trim();
  const counselText = fields.apiCounselText.value.trim();

  if (!customerNo || !counselText) {
    toast("고객번호와 상담 원문을 입력해 주세요.");
    return;
  }

  state.currentAnalysisId = null;
  fields.customerNo.value = customerNo;
  fields.counselText.value = counselText;
  $("inputStatus").textContent = "API 수신 완료";
  $("inputStatus").classList.add("ready");
  $("analysisMeta").textContent = "분석 전";
  $("analysisMeta").classList.remove("ready");
  $("confirmBtn").disabled = true;
  $("analyzeBtn").disabled = false;
  clearResultFields();
  $("inputPanel").scrollIntoView({ behavior: "smooth", block: "start" });
  toast("상담 데이터가 하단 입력된 상담 세팅 영역에 반영되었습니다.");
}

function clearResultFields() {
  state.currentAnalysisId = null;
  state.selectedClassificationIndex = null;
  renderClassificationCandidates(null, "전체", "전체");
  fields.vocYn.value = "N";
  fields.urgency.value = "일반";
  fields.customerSentiment.value = "중립";
  fields.keywords.value = "";
  fields.summary.value = "";
  fields.recommendedAction.value = "";
  fields.draftResult.value = "";
  $("analysisMeta").textContent = "분석 전";
  $("analysisMeta").classList.remove("ready");
  $("confirmBtn").disabled = true;
}

function renderSubCategoryOptions(selectEl, mainCategory, selectedValue) {
  const options = categoryOptions[mainCategory] || categoryOptions["기타"];
  selectEl.innerHTML = "";
  options.forEach((option) => {
    const node = document.createElement("option");
    node.value = option;
    node.textContent = option;
    selectEl.appendChild(node);
  });
  selectEl.value = options.includes(selectedValue) ? selectedValue : options[0];
}

function renderClassificationCandidates(candidates, mainCategory, subCategory) {
  const fallback = [
    { index: 1, mainCategory: mainCategory || "전체", subCategory: subCategory || "전체" },
    { index: 2, mainCategory: "전체", subCategory: "전체" },
    { index: 3, mainCategory: "전체", subCategory: "전체" }
  ];
  const list = (candidates && candidates.length ? candidates : fallback).slice(0, 3);
  const container = $("classificationCandidates");
  container.innerHTML = "";
  state.selectedClassificationIndex = null;

  list.forEach((candidate, idx) => {
    const normalized = normalizeCategory(candidate.mainCategory, candidate.subCategory);
    const row = document.createElement("div");
    row.className = "classification-row";
    row.innerHTML = `
      <input type="checkbox" class="classification-check" data-index="${candidate.index || idx + 1}">
      <span class="candidate-label">${idx + 1}순위</span>
      <select class="candidate-main" data-index="${candidate.index || idx + 1}"></select>
      <select class="candidate-sub" data-index="${candidate.index || idx + 1}"></select>
    `;
    container.appendChild(row);

    const mainSelect = row.querySelector(".candidate-main");
    Object.keys(categoryOptions).forEach((category) => {
      const option = document.createElement("option");
      option.value = category;
      option.textContent = category;
      mainSelect.appendChild(option);
    });
    mainSelect.value = normalized.mainCategory;

    const subSelect = row.querySelector(".candidate-sub");
    renderSubCategoryOptions(subSelect, mainSelect.value, normalized.subCategory);

    row.querySelector(".classification-check").addEventListener("change", (event) => {
      if (event.target.checked) {
        selectClassification(candidate.index || idx + 1);
      } else if (state.selectedClassificationIndex === Number(candidate.index || idx + 1)) {
        event.target.checked = true;
        toast("상담분류 후보는 반드시 하나 선택해야 합니다.");
      }
    });

    mainSelect.addEventListener("change", () => {
      renderSubCategoryOptions(subSelect, mainSelect.value);
    });
  });
}

function selectClassification(index) {
  state.selectedClassificationIndex = Number(index);
  document.querySelectorAll(".classification-check").forEach((checkbox) => {
    checkbox.checked = Number(checkbox.dataset.index) === state.selectedClassificationIndex;
  });
}

function getSelectedClassification() {
  const checked = document.querySelector(".classification-check:checked");
  if (!checked) {
    return null;
  }
  const row = checked.closest(".classification-row");
  return {
    index: Number(checked.dataset.index),
    mainCategory: row.querySelector(".candidate-main").value || "기타",
    subCategory: row.querySelector(".candidate-sub").value || "일반 문의"
  };
}

async function transcribeSelectedFile() {
  const file = fields.voiceFile.files && fields.voiceFile.files[0];
  if (!file) {
    toast("업로드할 파일을 선택해 주세요.");
    return null;
  }

  const formData = new FormData();
  formData.append("file", file);
  $("transcribeBtn").disabled = true;
  $("transcribeBtn").textContent = "STT 처리 중";

  try {
    const response = await fetch("/api/cs/ai-analysis/stt", {
      method: "POST",
      body: formData
    });
    const data = await response.json();
    if (!response.ok) {
      throw new Error(data.message || "음성 파일 STT 처리에 실패했습니다.");
    }

    fields.apiCounselText.value = data.transcript || "";
    state.transcribedFileKey = getSelectedVoiceFileKey();
    $("voiceStatus").textContent = `${data.fileName || "업로드 파일"} 전사 완료 · ${data.mockYn === "Y" ? "Mock" : "파일 내용"}`;
    return data;
  } catch (error) {
    $("voiceStatus").textContent = "실제 음성 STT API가 연결되어 있지 않아 오디오 내용을 읽을 수 없습니다.";
    toast(error.message);
    return null;
  } finally {
    $("transcribeBtn").disabled = false;
    $("transcribeBtn").textContent = "음성 파일 API 전송";
  }
}

async function transcribeVoiceFile() {
  const data = await transcribeSelectedFile();
  if (data) {
    await sendApiPayload();
  }
}

function clearApiPayload() {
  fields.apiCustomerNo.value = "";
  fields.apiCounselText.value = "";
  fields.voiceFile.value = "";
  state.transcribedFileKey = null;
  $("voiceStatus").textContent = "음성 파일 또는 전사 텍스트 파일을 업로드하면 API 상담원문에 세팅됩니다.";
  toast("API 수신 시뮬레이션 입력값을 초기화했습니다.");
}

function clearInputSetting() {
  fields.customerNo.value = "";
  fields.counselText.value = "";
  $("inputStatus").textContent = "API 수신 대기";
  $("inputStatus").classList.remove("ready");
  $("analyzeBtn").disabled = true;
  clearResultFields();
  toast("입력된 상담 세팅과 추천 결과를 초기화했습니다.");
}

function clearResultPanel() {
  clearResultFields();
  toast("AI 추천 결과를 초기화했습니다.");
}

async function confirmResult() {
  if (!state.currentAnalysisId) return;
  const selectedClassification = getSelectedClassification();
  if (!selectedClassification) {
    toast("상담분류 후보 3개 중 하나를 선택해야 저장할 수 있습니다.");
    return;
  }
  if (selectedClassification.mainCategory === "전체" || selectedClassification.subCategory === "전체") {
    toast("전체 분류는 조회/초기화용입니다. 실제 대분류와 중분류를 선택해 주세요.");
    return;
  }

  const payload = {
    summary: fields.summary.value,
    mainCategory: selectedClassification.mainCategory,
    subCategory: selectedClassification.subCategory,
    selectedClassificationIndex: selectedClassification.index,
    vocYn: fields.vocYn.value,
    urgency: fields.urgency.value,
    customerSentiment: fields.customerSentiment.value,
    keywords: fields.keywords.value.split(",").map((v) => v.trim()).filter(Boolean),
    recommendedAction: fields.recommendedAction.value,
    draftResult: fields.draftResult.value
  };
  const data = await requestJson(`/api/cs/ai-analysis/${state.currentAnalysisId}/confirm`, {
    method: "POST",
    body: JSON.stringify(payload)
  });
  fill(data);
  await loadHistory();
  toast("확정 처리되었습니다.");
}

async function loadHistory() {
  const list = await requestJson("/api/cs/ai-analysis");
  $("history").innerHTML = list.length ? "" : "<p>분석 이력이 없습니다.</p>";
  list.forEach((item) => {
    const node = document.createElement("article");
    node.className = "history-item";
    node.innerHTML = `
      <span class="badge">${item.confirmYn === "Y" ? "확정" : "미확정"}</span>
      <strong>${item.counselId}</strong>
      <dl class="history-meta">
        <div><dt>고객번호</dt><dd>${item.customerNo || "-"}</dd></div>
        <div><dt>대분류</dt><dd>${item.mainCategory || "-"}</dd></div>
        <div><dt>중분류</dt><dd>${item.subCategory || "-"}</dd></div>
        <div><dt>확정여부</dt><dd>${item.confirmYn || "N"}</dd></div>
      </dl>`;
    node.onclick = async () => {
      const detail = await requestJson(`/api/cs/ai-analysis/${item.analysisId}`);
      fill(detail);
      $("inputPanel").scrollIntoView({ top: 0, behavior: "smooth" });
    };
    $("history").appendChild(node);
  });
}

function setSample(kind) {
  fields.apiCustomerNo.value = "CUST001";
  if (kind === "order") {
    fields.apiCounselText.value = "고객이 카드 결제 승인 과정에서 결제 오류가 발생했고 주문이 정상 접수되었는지 확인을 요청함.";
  } else if (kind === "return") {
    fields.apiCounselText.value = "고객이 반품 접수 후 환불 처리가 지연되고 있다고 문의하며 빠른 확인을 요청함.";
  } else {
    fields.apiCounselText.value = "고객명 홍길동, 전화번호 010-1234-5678. 고객이 어제 주문한 상품이 아직 배송 출발하지 않았다고 문의함. 고객은 내일까지 받아야 한다고 요청했고, 지연 시 취소하겠다고 불만을 표시함.";
  }
}

$("sampleOrderBtn").onclick = () => setSample("order");
$("sampleDeliveryBtn").onclick = () => setSample("delivery");
$("sampleReturnBtn").onclick = () => setSample("return");
$("sendApiBtn").onclick = sendApiPayload;
$("transcribeBtn").onclick = transcribeVoiceFile;
$("analyzeBtn").onclick = analyze;
$("confirmBtn").onclick = confirmResult;
$("reloadBtn").onclick = loadHistory;
$("clearApiBtn").onclick = clearApiPayload;
$("clearInputBtn").onclick = clearInputSetting;
$("clearResultBtn").onclick = clearResultPanel;
$("alertOkBtn").onclick = closeAlert;
$("alertOverlay").addEventListener("click", (event) => {
  if (event.target === $("alertOverlay")) {
    closeAlert();
  }
});
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && !$("alertOverlay").hidden) {
    closeAlert();
  }
});

renderClassificationCandidates(null, "전체", "전체");
loadHistory().catch(() => {});
