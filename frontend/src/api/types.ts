export type Role = 'ADMIN' | 'ENGINEER' | 'VIEWER';
export type Visibility = 'ORGANIZATION' | 'TEAM' | 'PRIVATE';
export type DocumentStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED';
export type SourceType = 'DOCUMENT' | 'INCIDENT';
export type Severity = 'SEV1' | 'SEV2' | 'SEV3' | 'SEV4';
export type IncidentStatus = 'OPEN' | 'INVESTIGATING' | 'RESOLVED';
export type FeedbackReason = 'INCORRECT' | 'INCOMPLETE' | 'IRRELEVANT_SOURCES' | 'NOT_HELPFUL' | 'OTHER';

export interface User {
  id: number;
  username: string;
  email: string;
  displayName: string | null;
  role: Role;
  team: string | null;
  enabled: boolean;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface DocumentView {
  id: number;
  title: string;
  filename: string;
  contentType: string;
  sizeBytes: number;
  visibility: Visibility;
  team: string | null;
  ownerUsername: string;
  status: DocumentStatus;
  errorMessage: string | null;
  attempts: number;
  pageCount: number;
  chunkCount: number;
  createdAt: string;
  processedAt: string | null;
}

export interface Conversation {
  id: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export interface Source {
  citationNo: number;
  chunkId: number;
  sourceType: SourceType;
  sourceId: number;
  title: string;
  pageNumber: number | null;
  snippet: string;
  score: number;
  cited: boolean;
}

export interface Message {
  id: number;
  role: 'USER' | 'ASSISTANT';
  content: string;
  grounded: boolean | null;
  followUps: string[];
  sources: Source[];
  myRating: number | null;
  latencyMs: number | null;
  createdAt: string;
}

export interface AskResponse {
  conversation: Conversation;
  question: Message;
  answer: Message;
}

export interface Incident {
  id: number;
  title: string;
  service: string;
  severity: Severity;
  status: IncidentStatus;
  errorMessage: string | null;
  symptoms: string | null;
  rootCause: string | null;
  resolution: string | null;
  visibility: Visibility;
  team: string | null;
  createdBy: string;
  conversationId: number | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt: string | null;
}

export interface PlanItem {
  citations: number[];
}
export interface Cause extends PlanItem {
  description: string;
}
export interface Step extends PlanItem {
  title: string;
  detail: string;
}

export interface PlanSource {
  citationNo: number;
  sourceType: SourceType;
  sourceId: number;
  title: string;
  pageNumber: number | null;
  snippet: string;
  score: number;
}

export interface SimilarIncident {
  id: number;
  title: string;
  service: string;
  severity: Severity;
  status: IncidentStatus;
  resolution: string | null;
  similarity: number;
}

export interface TroubleshootResponse {
  grounded: boolean;
  summary: string;
  likelyCauses: Cause[];
  steps: Step[];
  escalation: string | null;
  sources: PlanSource[];
  similarIncidents: SimilarIncident[];
  latencyMs: number;
}

export interface FeedbackSummary {
  answers: number;
  groundedAnswers: number;
  groundedRate: number;
  ratings: number;
  helpful: number;
  notHelpful: number;
  satisfactionRate: number;
  negativeReasons: Partial<Record<FeedbackReason, number>>;
  recentNegative: { messageId: number; answerExcerpt: string; reason: FeedbackReason | null; comment: string | null; createdAt: string }[];
}

export interface EvalRun {
  id: number;
  status: 'RUNNING' | 'COMPLETED' | 'FAILED';
  caseCount: number;
  retrievalHitRate: number | null;
  mrr: number | null;
  citationPrecision: number | null;
  keywordCoverage: number | null;
  refusalAccuracy: number | null;
  unsupportedRate: number | null;
  passRate: number | null;
  avgLatencyMs: number | null;
  errorMessage: string | null;
  startedAt: string;
  finishedAt: string | null;
}

export interface EvalResult {
  id: number;
  caseId: string;
  question: string;
  answerable: boolean;
  retrievalHit: boolean;
  reciprocalRank: number;
  citationPrecision: number | null;
  keywordCoverage: number | null;
  refused: boolean;
  passed: boolean;
  answer: string;
  retrievedTitles: string;
  latencyMs: number;
}
