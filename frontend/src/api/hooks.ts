import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from './client';
import type {
  AskResponse, Conversation, DocumentView, EvalResult, EvalRun, FeedbackReason, FeedbackSummary, Incident,
  IncidentStatus, Message, Role, Severity, TroubleshootResponse, User, Visibility,
} from './types';

export const keys = {
  documents: ['documents'] as const,
  conversations: ['conversations'] as const,
  messages: (id: number) => ['conversations', id, 'messages'] as const,
  incidents: (status?: IncidentStatus) => ['incidents', status ?? 'all'] as const,
  feedbackSummary: ['admin', 'feedback'] as const,
  evaluations: ['admin', 'evaluations'] as const,
  evaluation: (id: number) => ['admin', 'evaluations', id] as const,
  users: ['admin', 'users'] as const,
};

// --- documents ---

export function useDocuments() {
  return useQuery({
    queryKey: keys.documents,
    queryFn: () => api<DocumentView[]>('/documents'),
    // Poll while anything is still being processed in the background.
    refetchInterval: (q) =>
      q.state.data?.some((d) => d.status === 'PENDING' || d.status === 'PROCESSING') ? 2000 : false,
  });
}

export function useUploadDocument() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { file: File; title?: string; visibility: Visibility; team?: string }) => {
      const form = new FormData();
      form.append('file', v.file);
      form.append('visibility', v.visibility);
      if (v.title) form.append('title', v.title);
      if (v.team) form.append('team', v.team);
      return api<DocumentView>('/documents', { method: 'POST', form });
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.documents }),
  });
}

export function useRetryDocument() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<DocumentView>(`/documents/${id}/retry`, { method: 'POST' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.documents }),
  });
}

export function useUpdateDocument() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { id: number; visibility: Visibility; team?: string | null; title?: string }) =>
      api<DocumentView>(`/documents/${v.id}`, { method: 'PATCH', body: v }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.documents }),
  });
}

export function useDeleteDocument() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/documents/${id}`, { method: 'DELETE' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.documents }),
  });
}

// --- conversations ---

export function useConversations() {
  return useQuery({ queryKey: keys.conversations, queryFn: () => api<Conversation[]>('/conversations') });
}

export function useMessages(conversationId: number | null) {
  return useQuery({
    queryKey: keys.messages(conversationId ?? 0),
    queryFn: () => api<Message[]>(`/conversations/${conversationId}/messages`),
    enabled: conversationId != null,
  });
}

export function useCreateConversation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => api<Conversation>('/conversations', { method: 'POST', body: {} }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.conversations }),
  });
}

export function useDeleteConversation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => api<void>(`/conversations/${id}`, { method: 'DELETE' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.conversations }),
  });
}

export function useAsk() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { conversationId: number; content: string }) =>
      api<AskResponse>(`/conversations/${v.conversationId}/messages`, { method: 'POST', body: { content: v.content } }),
    onSuccess: (res) => {
      qc.setQueryData<Message[]>(keys.messages(res.conversation.id), (old = []) => [...old, res.question, res.answer]);
      qc.invalidateQueries({ queryKey: keys.conversations });
    },
  });
}

export function useFeedback(conversationId: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { messageId: number; rating: 'UP' | 'DOWN'; reason?: FeedbackReason; comment?: string }) =>
      api('/feedback', { method: 'POST', body: v }),
    onSuccess: (_d, v) =>
      qc.setQueryData<Message[]>(keys.messages(conversationId), (old = []) =>
        old.map((m) => (m.id === v.messageId ? { ...m, myRating: v.rating === 'UP' ? 1 : -1 } : m)),
      ),
  });
}

// --- incidents ---

export function useIncidents(status?: IncidentStatus) {
  return useQuery({
    queryKey: keys.incidents(status),
    queryFn: () => api<Incident[]>(`/incidents${status ? `?status=${status}` : ''}`),
  });
}

export interface NewIncident {
  title: string;
  service: string;
  severity: Severity;
  errorMessage?: string;
  symptoms?: string;
  visibility?: Visibility;
  conversationId?: number;
}

export function useCreateIncident() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: NewIncident) => api<Incident>('/incidents', { method: 'POST', body: v }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['incidents'] }),
  });
}

export function useUpdateIncident() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...body }: { id: number; status?: IncidentStatus; rootCause?: string; resolution?: string; symptoms?: string }) =>
      api<Incident>(`/incidents/${id}`, { method: 'PATCH', body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['incidents'] }),
  });
}

export function useTroubleshoot() {
  return useMutation({
    mutationFn: (v: { errorMessage: string; service?: string; environment?: string; recentChanges?: string }) =>
      api<TroubleshootResponse>('/troubleshoot', { method: 'POST', body: v }),
  });
}

// --- admin ---

export function useFeedbackSummary() {
  return useQuery({ queryKey: keys.feedbackSummary, queryFn: () => api<FeedbackSummary>('/admin/feedback/summary') });
}

export function useEvaluations() {
  return useQuery({
    queryKey: keys.evaluations,
    queryFn: () => api<EvalRun[]>('/admin/evaluations'),
    refetchInterval: (q) => (q.state.data?.some((r) => r.status === 'RUNNING') ? 3000 : false),
  });
}

export function useEvaluation(id: number | null) {
  return useQuery({
    queryKey: keys.evaluation(id ?? 0),
    queryFn: () => api<{ run: EvalRun; results: EvalResult[] }>(`/admin/evaluations/${id}`),
    enabled: id != null,
    refetchInterval: (q) => (q.state.data?.run.status === 'RUNNING' ? 3000 : false),
  });
}

export function useStartEvaluation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => api<EvalRun>('/admin/evaluations', { method: 'POST' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.evaluations }),
  });
}

export function useUsers() {
  return useQuery({ queryKey: keys.users, queryFn: () => api<User[]>('/admin/users') });
}

export function useUpdateUser() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...body }: { id: number; role?: Role; team?: string; enabled?: boolean }) =>
      api<User>(`/admin/users/${id}`, { method: 'PATCH', body }),
    onSuccess: () => qc.invalidateQueries({ queryKey: keys.users }),
  });
}
