import { useState } from 'react';
import {
  Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Paper, Stack, Table, TableBody,
  TableCell, TableHead, TableRow, TextField, ToggleButton, ToggleButtonGroup, Typography,
} from '@mui/material';
import Add from '@mui/icons-material/Add';
import { useIncidents, useUpdateIncident } from '../api/hooks';
import type { Incident, IncidentStatus } from '../api/types';
import CreateIncidentDialog from '../components/CreateIncidentDialog';
import { IncidentStatusChip, SeverityChip } from '../components/StatusChip';

function IncidentDialog({ incident, onClose }: { incident: Incident; onClose: () => void }) {
  const update = useUpdateIncident();
  const [form, setForm] = useState({
    status: incident.status, rootCause: incident.rootCause ?? '', resolution: incident.resolution ?? '',
  });
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>#{incident.id} {incident.title}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Stack direction="row" spacing={1}>
            <SeverityChip severity={incident.severity} />
            <Typography variant="body2" color="text.secondary">{incident.service} · reported by {incident.createdBy}</Typography>
          </Stack>
          {incident.errorMessage && <Paper sx={{ p: 1.5, bgcolor: 'grey.50', fontFamily: 'monospace', fontSize: 13 }}>{incident.errorMessage}</Paper>}
          {incident.symptoms && <Typography variant="body2">{incident.symptoms}</Typography>}
          {update.error && <Alert severity="error">{update.error.message}</Alert>}
          <TextField select label="Status" value={form.status} sx={{ width: 200 }}
                     onChange={(e) => setForm({ ...form, status: e.target.value as IncidentStatus })}>
            {['OPEN', 'INVESTIGATING', 'RESOLVED'].map((s) => <MenuItem key={s} value={s}>{s.toLowerCase()}</MenuItem>)}
          </TextField>
          <TextField label="Root cause" multiline minRows={2} value={form.rootCause}
                     onChange={(e) => setForm({ ...form, rootCause: e.target.value })} />
          <TextField label="Resolution" multiline minRows={3} value={form.resolution}
                     helperText="Resolved incidents with a resolution are added to the knowledge base for future troubleshooting."
                     onChange={(e) => setForm({ ...form, resolution: e.target.value })} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        <Button variant="contained" disabled={update.isPending}
                onClick={() => update.mutate({ id: incident.id, ...form }, { onSuccess: onClose })}>Save</Button>
      </DialogActions>
    </Dialog>
  );
}

export default function IncidentsPage() {
  const [filter, setFilter] = useState<IncidentStatus | 'ALL'>('ALL');
  const incidents = useIncidents(filter === 'ALL' ? undefined : filter);
  const [selected, setSelected] = useState<Incident | null>(null);
  const [creating, setCreating] = useState(false);

  return (
    <Box sx={{ p: 3, maxWidth: 1200, mx: 'auto' }}>
      <Stack direction="row" sx={{ alignItems: 'center', mb: 3 }}>
        <Box sx={{ flex: 1 }}>
          <Typography variant="h5">Incidents</Typography>
          <Typography color="text.secondary">Open issues and the incident history DevSage learns from.</Typography>
        </Box>
        <Button variant="contained" startIcon={<Add />} onClick={() => setCreating(true)}>Open incident</Button>
      </Stack>
      <ToggleButtonGroup exclusive size="small" value={filter} onChange={(_, v) => v && setFilter(v)} sx={{ mb: 2 }}>
        {['ALL', 'OPEN', 'INVESTIGATING', 'RESOLVED'].map((s) => <ToggleButton key={s} value={s}>{s.toLowerCase()}</ToggleButton>)}
      </ToggleButtonGroup>
      <Paper>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>#</TableCell><TableCell>Title</TableCell><TableCell>Service</TableCell>
              <TableCell>Severity</TableCell><TableCell>Status</TableCell><TableCell>Opened</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {incidents.data?.length === 0 && (
              <TableRow><TableCell colSpan={6}><Typography color="text.secondary">No incidents.</Typography></TableCell></TableRow>
            )}
            {incidents.data?.map((i) => (
              <TableRow key={i.id} hover sx={{ cursor: 'pointer' }} onClick={() => setSelected(i)}>
                <TableCell>{i.id}</TableCell>
                <TableCell>{i.title}</TableCell>
                <TableCell>{i.service}</TableCell>
                <TableCell><SeverityChip severity={i.severity} /></TableCell>
                <TableCell><IncidentStatusChip status={i.status} /></TableCell>
                <TableCell>{new Date(i.createdAt).toLocaleDateString()}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Paper>
      {selected && <IncidentDialog incident={selected} onClose={() => setSelected(null)} />}
      {creating && <CreateIncidentDialog open onClose={() => setCreating(false)} />}
    </Box>
  );
}
