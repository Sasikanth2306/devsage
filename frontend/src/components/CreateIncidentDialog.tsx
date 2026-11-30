import { useState } from 'react';
import {
  Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField,
} from '@mui/material';
import { useCreateIncident, type NewIncident } from '../api/hooks';
import type { Incident, Severity, Visibility } from '../api/types';

export default function CreateIncidentDialog({ open, onClose, initial, onCreated }: {
  open: boolean;
  onClose: () => void;
  initial?: Partial<NewIncident>;
  onCreated?: (i: Incident) => void;
}) {
  const create = useCreateIncident();
  const [form, setForm] = useState<NewIncident>({
    title: '', service: '', severity: 'SEV3', errorMessage: '', symptoms: '', visibility: 'ORGANIZATION', ...initial,
  });
  const set = (k: keyof NewIncident) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value });

  const submit = () =>
    create.mutate(form, {
      onSuccess: (i) => {
        onCreated?.(i);
        onClose();
      },
    });

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>Open an incident</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          {create.error && <Alert severity="error">{create.error.message}</Alert>}
          <TextField label="Title" value={form.title} onChange={set('title')} required autoFocus />
          <Stack direction="row" spacing={2}>
            <TextField label="Service" value={form.service} onChange={set('service')} required sx={{ flex: 1 }} />
            <TextField select label="Severity" value={form.severity}
                       onChange={(e) => setForm({ ...form, severity: e.target.value as Severity })} sx={{ width: 120 }}>
              {['SEV1', 'SEV2', 'SEV3', 'SEV4'].map((s) => <MenuItem key={s} value={s}>{s}</MenuItem>)}
            </TextField>
            <TextField select label="Visible to" value={form.visibility}
                       onChange={(e) => setForm({ ...form, visibility: e.target.value as Visibility })} sx={{ width: 160 }}>
              <MenuItem value="ORGANIZATION">Everyone</MenuItem>
              <MenuItem value="TEAM">My team</MenuItem>
              <MenuItem value="PRIVATE">Only me</MenuItem>
            </TextField>
          </Stack>
          <TextField label="Error message" value={form.errorMessage} onChange={set('errorMessage')} multiline minRows={2} />
          <TextField label="Symptoms / what you tried" value={form.symptoms} onChange={set('symptoms')} multiline minRows={3} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={!form.title || !form.service || create.isPending}>
          Open incident
        </Button>
      </DialogActions>
    </Dialog>
  );
}
