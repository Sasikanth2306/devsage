import { useRef, useState } from 'react';
import {
  Alert, Box, Button, IconButton, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField,
  Tooltip, Typography,
} from '@mui/material';
import CloudUploadOutlined from '@mui/icons-material/CloudUploadOutlined';
import DeleteOutline from '@mui/icons-material/DeleteOutlined';
import Replay from '@mui/icons-material/Replay';
import { useDeleteDocument, useDocuments, useRetryDocument, useUpdateDocument, useUploadDocument } from '../api/hooks';
import type { Visibility } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { DocumentStatusChip } from '../components/StatusChip';

const fmtSize = (b: number) => (b > 1e6 ? `${(b / 1e6).toFixed(1)} MB` : `${Math.max(1, Math.round(b / 1e3))} KB`);
const VIS_LABEL: Record<Visibility, string> = { ORGANIZATION: 'Everyone', TEAM: 'Team', PRIVATE: 'Only me' };

export default function DocumentsPage() {
  const { user } = useAuth();
  const docs = useDocuments();
  const upload = useUploadDocument();
  const retry = useRetryDocument();
  const update = useUpdateDocument();
  const remove = useDeleteDocument();
  const fileRef = useRef<HTMLInputElement>(null);
  const [visibility, setVisibility] = useState<Visibility>(user?.role === 'ADMIN' ? 'ORGANIZATION' : user?.team ? 'TEAM' : 'PRIVATE');
  const [errors, setErrors] = useState<string[]>([]);

  const canUpload = user?.role !== 'VIEWER';
  const visibilityOptions: Visibility[] = user?.role === 'ADMIN' ? ['ORGANIZATION', 'TEAM', 'PRIVATE'] : user?.team ? ['TEAM', 'PRIVATE'] : ['PRIVATE'];

  const onFiles = async (files: File[]) => {
    const failed: string[] = [];
    for (const file of files) {
      try {
        await upload.mutateAsync({ file, visibility });
      } catch (e) {
        failed.push(`${file.name}: ${(e as Error).message}`);
      }
    }
    setErrors(failed);
  };

  return (
    <Box sx={{ p: 3, maxWidth: 1200, mx: 'auto' }}>
      <Typography variant="h5" sx={{ mb: 0.5 }}>Knowledge base</Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Runbooks, troubleshooting guides and design docs DevSage answers from. Processing runs in the background.
      </Typography>

      {canUpload && (
        <Paper sx={{ p: 3, mb: 3, borderStyle: 'dashed', textAlign: 'center', cursor: 'pointer' }}
               onClick={() => fileRef.current?.click()}
               onDragOver={(e) => e.preventDefault()}
               onDrop={(e) => { e.preventDefault(); onFiles([...e.dataTransfer.files]); }}>
          <CloudUploadOutlined color="primary" sx={{ fontSize: 40 }} />
          <Typography>Drop PDF, TXT or Markdown files here, or click to choose</Typography>
          <Stack direction="row" spacing={1} sx={{ justifyContent: 'center', alignItems: 'center', mt: 1.5 }}
                 onClick={(e) => e.stopPropagation()}>
            <Typography variant="body2" color="text.secondary">Visible to</Typography>
            <TextField select size="small" value={visibility} onChange={(e) => setVisibility(e.target.value as Visibility)}>
              {visibilityOptions.map((v) => (
                <MenuItem key={v} value={v}>{v === 'TEAM' ? `Team (${user?.team})` : VIS_LABEL[v]}</MenuItem>
              ))}
            </TextField>
          </Stack>
          <input ref={fileRef} type="file" multiple hidden accept=".pdf,.txt,.md,.markdown"
                 onChange={(e) => { onFiles([...(e.target.files ?? [])]); e.target.value = ''; }} />
        </Paper>
      )}
      {errors.map((e) => <Alert key={e} severity="warning" sx={{ mb: 1 }} onClose={() => setErrors(errors.filter((x) => x !== e))}>{e}</Alert>)}

      <Paper>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Title</TableCell>
              <TableCell>Status</TableCell>
              <TableCell>Visible to</TableCell>
              <TableCell>Owner</TableCell>
              <TableCell align="right">Pages</TableCell>
              <TableCell align="right">Chunks</TableCell>
              <TableCell align="right">Size</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {docs.data?.length === 0 && (
              <TableRow><TableCell colSpan={8}><Typography color="text.secondary">No documents yet.</Typography></TableCell></TableRow>
            )}
            {docs.data?.map((d) => {
              const mine = user?.role === 'ADMIN' || d.ownerUsername === user?.username;
              return (
                <TableRow key={d.id} hover>
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 600 }}>{d.title}</Typography>
                    <Typography variant="caption" color="text.secondary">{d.filename}</Typography>
                  </TableCell>
                  <TableCell><DocumentStatusChip status={d.status} error={d.errorMessage} /></TableCell>
                  <TableCell>
                    {mine ? (
                      <TextField select size="small" variant="standard" value={d.visibility}
                                 onChange={(e) => update.mutate({ id: d.id, visibility: e.target.value as Visibility, team: d.team })}>
                        {(visibilityOptions.includes(d.visibility) ? visibilityOptions : [d.visibility, ...visibilityOptions]).map((v) => (
                          <MenuItem key={v} value={v}>{v === 'TEAM' ? `Team (${d.team ?? user?.team})` : VIS_LABEL[v]}</MenuItem>
                        ))}
                      </TextField>
                    ) : d.visibility === 'TEAM' ? `Team (${d.team})` : VIS_LABEL[d.visibility]}
                  </TableCell>
                  <TableCell>{d.ownerUsername}</TableCell>
                  <TableCell align="right">{d.pageCount || '–'}</TableCell>
                  <TableCell align="right">{d.chunkCount || '–'}</TableCell>
                  <TableCell align="right">{fmtSize(d.sizeBytes)}</TableCell>
                  <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                    {mine && d.status === 'FAILED' && (
                      <Tooltip title="Retry processing"><IconButton size="small" onClick={() => retry.mutate(d.id)}><Replay fontSize="small" /></IconButton></Tooltip>
                    )}
                    {mine && (
                      <Tooltip title="Delete"><IconButton size="small" onClick={() => remove.mutate(d.id)}><DeleteOutline fontSize="small" /></IconButton></Tooltip>
                    )}
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </Paper>
      {update.error && <Alert severity="error" sx={{ mt: 2 }}>{update.error.message}</Alert>}
      {upload.isPending && <Button disabled sx={{ mt: 2 }}>Uploading…</Button>}
    </Box>
  );
}
