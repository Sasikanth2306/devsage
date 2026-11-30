import { Box, Button, Chip, Paper, Stack, Typography } from '@mui/material';
import VerifiedOutlined from '@mui/icons-material/VerifiedOutlined';
import HelpOutline from '@mui/icons-material/HelpOutlineOutlined';
import WarningAmberOutlined from '@mui/icons-material/WarningAmberOutlined';
import Markdown from 'react-markdown';
import type { Message } from '../api/types';
import Citations from './Citations';
import FeedbackControls from './FeedbackControls';

export default function AnswerBubble({ message, conversationId, onFollowUp, onOpenIncident }: {
  message: Message;
  conversationId: number;
  onFollowUp: (q: string) => void;
  onOpenIncident: () => void;
}) {
  if (message.role === 'USER') {
    return (
      <Box sx={{ alignSelf: 'flex-end', maxWidth: '75%', bgcolor: 'primary.main', color: 'primary.contrastText', px: 2, py: 1.25, borderRadius: 3 }}>
        <Typography sx={{ whiteSpace: 'pre-wrap' }}>{message.content}</Typography>
      </Box>
    );
  }

  const refused = message.grounded === false && message.sources.length === 0;
  const status = message.grounded
    ? <Chip size="small" color="success" variant="outlined" icon={<VerifiedOutlined />} label="Grounded in sources" />
    : refused
      ? <Chip size="small" color="warning" variant="outlined" icon={<HelpOutline />} label="Not enough information" />
      : <Chip size="small" color="warning" variant="outlined" icon={<WarningAmberOutlined />} label="Not backed by a citation" />;

  return (
    <Paper sx={{ alignSelf: 'flex-start', maxWidth: '85%', p: 2 }}>
      <Stack direction="row" spacing={1} sx={{ mb: 1, alignItems: 'center' }}>
        {status}
        {message.latencyMs != null && (
          <Typography variant="caption" color="text.secondary">{(message.latencyMs / 1000).toFixed(1)}s</Typography>
        )}
        <Box sx={{ flex: 1 }} />
        <FeedbackControls conversationId={conversationId} messageId={message.id} rating={message.myRating} />
      </Stack>
      <Box sx={{ '& p': { my: 0.75 }, '& pre': { bgcolor: 'grey.100', p: 1, borderRadius: 1, overflowX: 'auto' } }}>
        <Markdown>{message.content}</Markdown>
      </Box>
      <Citations items={message.sources} />
      {message.followUps.length > 0 && (
        <Stack direction="row" spacing={1} sx={{ mt: 1.5, flexWrap: 'wrap', rowGap: 1 }}>
          {message.followUps.map((q) => (
            <Chip key={q} label={q} variant="outlined" onClick={() => onFollowUp(q)} />
          ))}
        </Stack>
      )}
      {!message.grounded && (
        <Button size="small" color="warning" sx={{ mt: 1.5 }} onClick={onOpenIncident}>
          Still stuck? Open an incident
        </Button>
      )}
    </Paper>
  );
}
