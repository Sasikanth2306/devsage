import { useState } from 'react';
import { Box, Chip, Collapse, Link, Paper, Stack, Typography } from '@mui/material';
import DescriptionOutlined from '@mui/icons-material/DescriptionOutlined';
import ReportProblemOutlined from '@mui/icons-material/ReportProblemOutlined';
import type { SourceType } from '../api/types';

export interface CitationItem {
  citationNo: number;
  sourceType: SourceType;
  sourceId: number;
  title: string;
  pageNumber: number | null;
  snippet: string;
  score: number;
  cited?: boolean;
}

/** Lists the passages behind an answer: source file or incident, page, match score and the exact text. */
export default function Citations({ items, onlyCited = false }: { items: CitationItem[]; onlyCited?: boolean }) {
  const [open, setOpen] = useState<number | null>(null);
  const shown = onlyCited ? items.filter((s) => s.cited !== false) : items;
  if (shown.length === 0) return null;

  return (
    <Stack spacing={1} sx={{ mt: 1.5 }}>
      <Typography variant="caption" color="text.secondary" sx={{ fontWeight: 600, textTransform: 'uppercase' }}>
        Sources
      </Typography>
      {shown.map((s) => (
        <Paper key={s.citationNo} sx={{ p: 1.25, bgcolor: s.cited === false ? 'transparent' : 'grey.50' }}>
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            <Chip size="small" color={s.cited === false ? 'default' : 'primary'} label={`[${s.citationNo}]`} />
            {s.sourceType === 'INCIDENT'
              ? <ReportProblemOutlined fontSize="small" color="warning" />
              : <DescriptionOutlined fontSize="small" color="action" />}
            <Typography variant="body2" sx={{ fontWeight: 600, flex: 1 }} noWrap>
              {s.title}
              {s.pageNumber != null && <Typography component="span" variant="body2" color="text.secondary"> · page {s.pageNumber}</Typography>}
            </Typography>
            <Typography variant="caption" color="text.secondary">{Math.round(s.score * 100)}% match</Typography>
            <Link component="button" variant="caption" onClick={() => setOpen(open === s.citationNo ? null : s.citationNo)}>
              {open === s.citationNo ? 'Hide passage' : 'Show passage'}
            </Link>
          </Stack>
          <Collapse in={open === s.citationNo}>
            <Box sx={{ mt: 1, pl: 1.5, borderLeft: 3, borderColor: 'primary.light' }}>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>{s.snippet}</Typography>
            </Box>
          </Collapse>
        </Paper>
      ))}
    </Stack>
  );
}
