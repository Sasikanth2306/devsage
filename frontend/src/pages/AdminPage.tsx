import { useState } from 'react';
import {
  Alert, Box, Button, Chip, LinearProgress, MenuItem, Paper, Stack, Switch, Tab, Table, TableBody, TableCell, TableHead,
  TableRow, Tabs, TextField, Tooltip, Typography,
} from '@mui/material';
import PlayArrow from '@mui/icons-material/PlayArrow';
import {
  useEvaluation, useEvaluations, useFeedbackSummary, useStartEvaluation, useUpdateUser, useUsers,
} from '../api/hooks';
import type { EvalRun, Role } from '../api/types';

const pct = (v: number | null | undefined) => (v == null ? '–' : `${Math.round(v * 100)}%`);

function Stat({ label, value, hint }: { label: string; value: string; hint?: string }) {
  return (
    <Tooltip title={hint ?? ''}>
      <Paper sx={{ p: 2, flex: 1, minWidth: 150 }}>
        <Typography variant="caption" color="text.secondary">{label}</Typography>
        <Typography variant="h5">{value}</Typography>
      </Paper>
    </Tooltip>
  );
}

function QualityTab() {
  const summary = useFeedbackSummary();
  const s = summary.data;
  if (!s) return <LinearProgress />;
  return (
    <Stack spacing={2}>
      <Stack direction="row" spacing={2} sx={{ flexWrap: 'wrap', rowGap: 2 }}>
        <Stat label="Answers given" value={String(s.answers)} />
        <Stat label="Grounded answers" value={pct(s.groundedRate)} hint="Answers that cited at least one source" />
        <Stat label="Ratings" value={String(s.ratings)} />
        <Stat label="Helpful" value={pct(s.satisfactionRate)} hint="Thumbs up / all ratings" />
      </Stack>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h6" sx={{ mb: 1 }}>Why answers were rated down</Typography>
        <Stack direction="row" spacing={1}>
          {Object.entries(s.negativeReasons).length === 0 && <Typography color="text.secondary">No negative feedback yet.</Typography>}
          {Object.entries(s.negativeReasons).map(([r, n]) => <Chip key={r} label={`${r.toLowerCase().replace('_', ' ')}: ${n}`} />)}
        </Stack>
      </Paper>
      <Paper sx={{ p: 2 }}>
        <Typography variant="h6" sx={{ mb: 1 }}>Recent negative feedback</Typography>
        {s.recentNegative.map((n) => (
          <Box key={n.messageId} sx={{ py: 1, borderBottom: 1, borderColor: 'divider' }}>
            <Typography variant="body2">{n.answerExcerpt}</Typography>
            <Typography variant="caption" color="text.secondary">{n.reason?.toLowerCase()} {n.comment && `· "${n.comment}"`}</Typography>
          </Box>
        ))}
      </Paper>
    </Stack>
  );
}

function RunDetail({ id }: { id: number }) {
  const detail = useEvaluation(id);
  if (!detail.data) return <LinearProgress />;
  const { run, results } = detail.data;
  return (
    <Paper sx={{ mt: 2 }}>
      {run.status === 'RUNNING' && <LinearProgress />}
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Case</TableCell><TableCell>Question</TableCell><TableCell>Result</TableCell>
            <TableCell align="right">RR</TableCell><TableCell align="right">Citation precision</TableCell>
            <TableCell align="right">Keyword coverage</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {results.map((r) => (
            <TableRow key={r.id}>
              <TableCell>{r.caseId}</TableCell>
              <TableCell sx={{ maxWidth: 380 }}>
                <Tooltip title={r.answer}><span>{r.question}</span></Tooltip>
                {!r.answerable && <Chip size="small" label="should refuse" sx={{ ml: 1 }} />}
              </TableCell>
              <TableCell>
                <Chip size="small" color={r.passed ? 'success' : 'error'} label={r.passed ? 'pass' : 'fail'} />
                {r.refused && <Chip size="small" variant="outlined" label="refused" sx={{ ml: 0.5 }} />}
              </TableCell>
              <TableCell align="right">{r.reciprocalRank.toFixed(2)}</TableCell>
              <TableCell align="right">{pct(r.citationPrecision)}</TableCell>
              <TableCell align="right">{pct(r.keywordCoverage)}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Paper>
  );
}

function EvaluationTab() {
  const runs = useEvaluations();
  const start = useStartEvaluation();
  const [selected, setSelected] = useState<number | null>(null);
  const latest: EvalRun | undefined = runs.data?.find((r) => r.status === 'COMPLETED');

  return (
    <Stack spacing={2}>
      <Stack direction="row" sx={{ alignItems: 'center' }}>
        <Typography color="text.secondary" sx={{ flex: 1 }}>
          Runs the labelled question set through the real retrieval and answer pipeline.
        </Typography>
        <Button variant="contained" startIcon={<PlayArrow />} disabled={start.isPending || runs.data?.some((r) => r.status === 'RUNNING')}
                onClick={() => start.mutate(undefined, { onSuccess: (r) => setSelected(r.id) })}>Run evaluation</Button>
      </Stack>
      {start.error && <Alert severity="error">{start.error.message}</Alert>}
      {latest && (
        <Stack direction="row" spacing={2} sx={{ flexWrap: 'wrap', rowGap: 2 }}>
          <Stat label="Pass rate" value={pct(latest.passRate)} />
          <Stat label="Retrieval hit rate" value={pct(latest.retrievalHitRate)} hint="Answerable questions where an expected source was retrieved" />
          <Stat label="MRR" value={latest.mrr?.toFixed(2) ?? '–'} hint="Mean reciprocal rank of the first relevant source" />
          <Stat label="Citation precision" value={pct(latest.citationPrecision)} hint="Cited sources that were expected sources" />
          <Stat label="Keyword coverage" value={pct(latest.keywordCoverage)} hint="Expected facts present in answers" />
          <Stat label="Correct refusals" value={pct(latest.refusalAccuracy)} hint="Unanswerable questions that DevSage declined" />
          <Stat label="Unsupported answers" value={pct(latest.unsupportedRate)} hint="Lower is better" />
        </Stack>
      )}
      <Paper>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Run</TableCell><TableCell>Status</TableCell><TableCell>Started</TableCell>
              <TableCell align="right">Pass rate</TableCell><TableCell align="right">Avg latency</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {runs.data?.map((r) => (
              <TableRow key={r.id} hover selected={r.id === selected} sx={{ cursor: 'pointer' }} onClick={() => setSelected(r.id)}>
                <TableCell>#{r.id}</TableCell>
                <TableCell><Chip size="small" label={r.status.toLowerCase()} color={r.status === 'COMPLETED' ? 'success' : r.status === 'FAILED' ? 'error' : 'info'} /></TableCell>
                <TableCell>{new Date(r.startedAt).toLocaleString()}</TableCell>
                <TableCell align="right">{pct(r.passRate)}</TableCell>
                <TableCell align="right">{r.avgLatencyMs ? `${(r.avgLatencyMs / 1000).toFixed(1)}s` : '–'}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Paper>
      {selected != null && <RunDetail id={selected} />}
    </Stack>
  );
}

function UsersTab() {
  const users = useUsers();
  const update = useUpdateUser();
  return (
    <Paper>
      <Table size="small">
        <TableHead>
          <TableRow><TableCell>User</TableCell><TableCell>Email</TableCell><TableCell>Role</TableCell><TableCell>Team</TableCell><TableCell>Enabled</TableCell></TableRow>
        </TableHead>
        <TableBody>
          {users.data?.map((u) => (
            <TableRow key={u.id}>
              <TableCell>{u.username}</TableCell>
              <TableCell>{u.email}</TableCell>
              <TableCell>
                <TextField select size="small" variant="standard" value={u.role}
                           onChange={(e) => update.mutate({ id: u.id, role: e.target.value as Role })}>
                  {['ADMIN', 'ENGINEER', 'VIEWER'].map((r) => <MenuItem key={r} value={r}>{r.toLowerCase()}</MenuItem>)}
                </TextField>
              </TableCell>
              <TableCell>
                <TextField size="small" variant="standard" defaultValue={u.team ?? ''} placeholder="none"
                           onBlur={(e) => e.target.value !== (u.team ?? '') && update.mutate({ id: u.id, team: e.target.value })} />
              </TableCell>
              <TableCell><Switch size="small" checked={u.enabled} onChange={(e) => update.mutate({ id: u.id, enabled: e.target.checked })} /></TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Paper>
  );
}

export default function AdminPage() {
  const [tab, setTab] = useState(0);
  return (
    <Box sx={{ p: 3, maxWidth: 1200, mx: 'auto' }}>
      <Typography variant="h5" sx={{ mb: 2 }}>Quality & admin</Typography>
      <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2 }}>
        <Tab label="Answer quality" />
        <Tab label="Evaluation" />
        <Tab label="Users" />
      </Tabs>
      {tab === 0 && <QualityTab />}
      {tab === 1 && <EvaluationTab />}
      {tab === 2 && <UsersTab />}
    </Box>
  );
}
