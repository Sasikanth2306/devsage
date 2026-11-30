import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert, Box, Button, Chip, CircularProgress, List, ListItem, ListItemText, Paper, Stack, TextField, Typography,
} from '@mui/material';
import { useTroubleshoot } from '../api/hooks';
import Citations from '../components/Citations';
import CreateIncidentDialog from '../components/CreateIncidentDialog';
import { IncidentStatusChip, SeverityChip } from '../components/StatusChip';

const Refs = ({ ids }: { ids: number[] }) => (
  <>{ids.map((n) => <Chip key={n} size="small" label={`[${n}]`} sx={{ ml: 0.5, height: 20 }} />)}</>
);

export default function TroubleshootPage() {
  const navigate = useNavigate();
  const troubleshoot = useTroubleshoot();
  const [form, setForm] = useState({ errorMessage: '', service: '', environment: 'production', recentChanges: '' });
  const [incidentOpen, setIncidentOpen] = useState(false);
  const plan = troubleshoot.data;

  return (
    <Box sx={{ p: 3, maxWidth: 1100, mx: 'auto' }}>
      <Typography variant="h5" sx={{ mb: 0.5 }}>Troubleshoot an incident</Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Paste the error. DevSage finds similar past incidents and the relevant runbooks, then proposes a cited plan.
      </Typography>

      <Paper sx={{ p: 2.5, mb: 3 }} component="form"
             onSubmit={(e) => { e.preventDefault(); troubleshoot.mutate(form); }}>
        <Stack spacing={2}>
          <TextField label="Error message or symptom" required multiline minRows={3} value={form.errorMessage}
                     placeholder="e.g. HTTP 503 Service Unavailable from payment-service after deployment"
                     onChange={(e) => setForm({ ...form, errorMessage: e.target.value })} />
          <Stack direction="row" spacing={2}>
            <TextField label="Service" value={form.service} onChange={(e) => setForm({ ...form, service: e.target.value })} sx={{ flex: 1 }} />
            <TextField label="Environment" value={form.environment} onChange={(e) => setForm({ ...form, environment: e.target.value })} sx={{ flex: 1 }} />
          </Stack>
          <TextField label="Recent changes (deploys, config, traffic)" value={form.recentChanges}
                     onChange={(e) => setForm({ ...form, recentChanges: e.target.value })} />
          <Box>
            <Button type="submit" variant="contained" disabled={!form.errorMessage.trim() || troubleshoot.isPending}>
              {troubleshoot.isPending ? <CircularProgress size={18} color="inherit" /> : 'Build troubleshooting plan'}
            </Button>
          </Box>
        </Stack>
      </Paper>

      {troubleshoot.error && <Alert severity="error">{troubleshoot.error.message}</Alert>}

      {plan && (
        <Stack spacing={2}>
          <Alert severity={plan.grounded ? 'info' : 'warning'}
                 action={<Button color="inherit" size="small" onClick={() => setIncidentOpen(true)}>Open incident</Button>}>
            {plan.summary}
          </Alert>

          {plan.similarIncidents.length > 0 && (
            <Paper sx={{ p: 2 }}>
              <Typography variant="h6" sx={{ mb: 1 }}>Similar past incidents</Typography>
              <List dense disablePadding>
                {plan.similarIncidents.map((i) => (
                  <ListItem key={i.id} disableGutters secondaryAction={<Typography variant="caption">{Math.round(i.similarity * 100)}% similar</Typography>}>
                    <ListItemText
                      primary={<Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}><span>#{i.id} {i.title}</span><SeverityChip severity={i.severity} /><IncidentStatusChip status={i.status} /></Stack>}
                      secondary={i.resolution ? `Resolution: ${i.resolution}` : 'No resolution recorded yet'} />
                  </ListItem>
                ))}
              </List>
            </Paper>
          )}

          {plan.likelyCauses.length > 0 && (
            <Paper sx={{ p: 2 }}>
              <Typography variant="h6" sx={{ mb: 1 }}>Likely causes</Typography>
              <List dense disablePadding>
                {plan.likelyCauses.map((c, i) => (
                  <ListItem key={i} disableGutters><ListItemText primary={<>{c.description}<Refs ids={c.citations} /></>} /></ListItem>
                ))}
              </List>
            </Paper>
          )}

          {plan.steps.length > 0 && (
            <Paper sx={{ p: 2 }}>
              <Typography variant="h6" sx={{ mb: 1 }}>Plan</Typography>
              <List dense disablePadding component="ol" sx={{ listStyle: 'decimal', pl: 3 }}>
                {plan.steps.map((s, i) => (
                  <ListItem key={i} disableGutters sx={{ display: 'list-item' }}>
                    <ListItemText primary={<><b>{s.title}</b><Refs ids={s.citations} /></>} secondary={s.detail} />
                  </ListItem>
                ))}
              </List>
              {plan.escalation && <Alert severity="warning" sx={{ mt: 1 }}>Escalation: {plan.escalation}</Alert>}
            </Paper>
          )}

          <Citations items={plan.sources} />
        </Stack>
      )}

      {incidentOpen && (
        <CreateIncidentDialog open onClose={() => setIncidentOpen(false)}
                              initial={{ title: form.errorMessage.slice(0, 120), service: form.service, errorMessage: form.errorMessage, symptoms: form.recentChanges ? `Recent changes: ${form.recentChanges}` : '' }}
                              onCreated={() => navigate('/incidents')} />
      )}
    </Box>
  );
}
