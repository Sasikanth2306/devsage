import { useState } from 'react';
import {
  Button, Dialog, DialogActions, DialogContent, DialogTitle, IconButton, MenuItem, Stack, TextField, Tooltip,
} from '@mui/material';
import ThumbUpAltOutlined from '@mui/icons-material/ThumbUpAltOutlined';
import ThumbUpAlt from '@mui/icons-material/ThumbUpAlt';
import ThumbDownAltOutlined from '@mui/icons-material/ThumbDownAltOutlined';
import ThumbDownAlt from '@mui/icons-material/ThumbDownAlt';
import { useFeedback } from '../api/hooks';
import type { FeedbackReason } from '../api/types';

const REASONS: { value: FeedbackReason; label: string }[] = [
  { value: 'INCORRECT', label: 'Incorrect' },
  { value: 'INCOMPLETE', label: 'Incomplete' },
  { value: 'IRRELEVANT_SOURCES', label: 'Irrelevant sources' },
  { value: 'NOT_HELPFUL', label: 'Not helpful' },
  { value: 'OTHER', label: 'Other' },
];

export default function FeedbackControls({ conversationId, messageId, rating }: {
  conversationId: number;
  messageId: number;
  rating: number | null;
}) {
  const feedback = useFeedback(conversationId);
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState<FeedbackReason>('INCORRECT');
  const [comment, setComment] = useState('');

  return (
    <>
      <Tooltip title="Helpful">
        <IconButton size="small" onClick={() => feedback.mutate({ messageId, rating: 'UP' })}>
          {rating === 1 ? <ThumbUpAlt fontSize="small" color="primary" /> : <ThumbUpAltOutlined fontSize="small" />}
        </IconButton>
      </Tooltip>
      <Tooltip title="Not helpful">
        <IconButton size="small" onClick={() => setOpen(true)}>
          {rating === -1 ? <ThumbDownAlt fontSize="small" color="error" /> : <ThumbDownAltOutlined fontSize="small" />}
        </IconButton>
      </Tooltip>
      <Dialog open={open} onClose={() => setOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>What was wrong?</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField select label="Reason" value={reason} onChange={(e) => setReason(e.target.value as FeedbackReason)}>
              {REASONS.map((r) => <MenuItem key={r.value} value={r.value}>{r.label}</MenuItem>)}
            </TextField>
            <TextField label="Comment (optional)" value={comment} onChange={(e) => setComment(e.target.value)}
                       multiline minRows={3} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setOpen(false)}>Cancel</Button>
          <Button variant="contained" onClick={() => {
            feedback.mutate({ messageId, rating: 'DOWN', reason, comment: comment || undefined });
            setOpen(false);
          }}>Send feedback</Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
