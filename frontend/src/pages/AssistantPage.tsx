import { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  Alert, Box, Button, CircularProgress, IconButton, List, ListItemButton, ListItemText, Paper, Stack, TextField, Typography,
} from '@mui/material';
import Add from '@mui/icons-material/Add';
import DeleteOutline from '@mui/icons-material/DeleteOutlined';
import Send from '@mui/icons-material/Send';
import { useAsk, useConversations, useCreateConversation, useDeleteConversation, useMessages } from '../api/hooks';
import AnswerBubble from '../components/AnswerBubble';
import CreateIncidentDialog from '../components/CreateIncidentDialog';

const EXAMPLES = [
  'Our payment service is returning HTTP 503 errors after deployment. What should I check first?',
  "What causes 'Connection is not available, request timed out after 30000ms'?",
  'We see a sudden spike of 401 errors across all services. Why?',
];

export default function AssistantPage() {
  const params = useParams();
  const navigate = useNavigate();
  const conversationId = params.conversationId ? Number(params.conversationId) : null;

  const conversations = useConversations();
  const messages = useMessages(conversationId);
  const create = useCreateConversation();
  const remove = useDeleteConversation();
  const ask = useAsk();

  const [input, setInput] = useState('');
  const [pending, setPending] = useState<string | null>(null);
  const [incidentOpen, setIncidentOpen] = useState(false);
  const endRef = useRef<HTMLDivElement>(null);

  // Braces matter: newer Chrome returns a Promise from scrollIntoView, and an effect must return nothing or a
  // cleanup function. Returning the Promise crashed React ("destroy is not a function").
  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.data, pending]);

  const send = async (text: string) => {
    const content = text.trim();
    if (!content || ask.isPending) return;
    setInput('');
    setPending(content);
    try {
      let id = conversationId;
      if (id == null) {
        id = (await create.mutateAsync()).id;
        navigate(`/c/${id}`);
      }
      await ask.mutateAsync({ conversationId: id, content });
    } catch {
      // The error is shown from ask.error / create.error below; nothing else to do here.
    } finally {
      setPending(null);
    }
  };

  const lastQuestion = [...(messages.data ?? [])].reverse().find((m) => m.role === 'USER')?.content ?? '';

  return (
    <Box sx={{ display: 'flex', height: '100%' }}>
      <Box sx={{ width: 260, borderRight: 1, borderColor: 'divider', display: 'flex', flexDirection: 'column', bgcolor: 'background.paper' }}>
        <Box sx={{ p: 1.5 }}>
          <Button fullWidth variant="outlined" startIcon={<Add />} onClick={() => navigate('/')}>New conversation</Button>
        </Box>
        <List dense sx={{ overflow: 'auto', flex: 1, px: 1 }}>
          {conversations.data?.map((c) => (
            <ListItemButton key={c.id} selected={c.id === conversationId} onClick={() => navigate(`/c/${c.id}`)}
                            sx={{ borderRadius: 2, '&:hover .del': { visibility: 'visible' } }}>
              <ListItemText primary={c.title} secondary={new Date(c.updatedAt).toLocaleString()}
                            slotProps={{ primary: { noWrap: true } }} />
              <IconButton className="del" size="small" sx={{ visibility: 'hidden' }} onClick={(e) => {
                e.stopPropagation();
                remove.mutate(c.id);
                if (c.id === conversationId) navigate('/');
              }}><DeleteOutline fontSize="small" /></IconButton>
            </ListItemButton>
          ))}
        </List>
      </Box>

      <Box sx={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0 }}>
        <Box sx={{ flex: 1, overflow: 'auto', p: 3 }}>
          <Stack spacing={2} sx={{ maxWidth: 920, mx: 'auto' }}>
            {conversationId == null && !pending && (
              <Box sx={{ textAlign: 'center', mt: 6 }}>
                <Typography variant="h5">Ask DevSage</Typography>
                <Typography color="text.secondary" sx={{ mb: 3 }}>
                  Answers come only from your company's runbooks, docs and incident history, with sources.
                </Typography>
                <Stack spacing={1} sx={{ alignItems: 'center' }}>
                  {EXAMPLES.map((q) => (
                    <Paper key={q} sx={{ px: 2, py: 1, cursor: 'pointer', maxWidth: 640, '&:hover': { borderColor: 'primary.main' } }}
                           onClick={() => send(q)}>
                      <Typography variant="body2">{q}</Typography>
                    </Paper>
                  ))}
                </Stack>
              </Box>
            )}
            {messages.data?.map((m) => (
              <AnswerBubble key={m.id} message={m} conversationId={conversationId!} onFollowUp={send}
                            onOpenIncident={() => setIncidentOpen(true)} />
            ))}
            {pending && (
              <>
                <Box sx={{ alignSelf: 'flex-end', maxWidth: '75%', bgcolor: 'primary.main', color: 'primary.contrastText', px: 2, py: 1.25, borderRadius: 3 }}>
                  <Typography sx={{ whiteSpace: 'pre-wrap' }}>{pending}</Typography>
                </Box>
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center', color: 'text.secondary' }}>
                  <CircularProgress size={16} />
                  <Typography variant="body2">Searching the knowledge base…</Typography>
                </Stack>
              </>
            )}
            {(ask.error || create.error) && (
              <Alert severity="error">{(ask.error ?? create.error)?.message}</Alert>
            )}
            <div ref={endRef} />
          </Stack>
        </Box>
        <Box component="form" onSubmit={(e) => { e.preventDefault(); send(input); }}
             sx={{ p: 2, borderTop: 1, borderColor: 'divider', bgcolor: 'background.paper' }}>
          <Stack direction="row" spacing={1} sx={{ maxWidth: 920, mx: 'auto' }}>
            <TextField fullWidth multiline maxRows={6} placeholder="Describe the issue or paste the error message…"
                       value={input} onChange={(e) => setInput(e.target.value)}
                       onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(input); } }} />
            <IconButton type="submit" color="primary" disabled={!input.trim() || ask.isPending}><Send /></IconButton>
          </Stack>
        </Box>
      </Box>
      {incidentOpen && (
        <CreateIncidentDialog open onClose={() => setIncidentOpen(false)}
                              initial={{ title: lastQuestion.slice(0, 120), errorMessage: lastQuestion, conversationId: conversationId ?? undefined }}
                              onCreated={() => navigate('/incidents')} />
      )}
    </Box>
  );
}
