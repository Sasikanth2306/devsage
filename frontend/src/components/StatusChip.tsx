import { Chip, Tooltip } from '@mui/material';
import type { DocumentStatus, IncidentStatus, Severity } from '../api/types';

const docColor = { PENDING: 'default', PROCESSING: 'info', READY: 'success', FAILED: 'error' } as const;
const incColor = { OPEN: 'error', INVESTIGATING: 'warning', RESOLVED: 'success' } as const;
const sevColor = { SEV1: 'error', SEV2: 'warning', SEV3: 'info', SEV4: 'default' } as const;

export function DocumentStatusChip({ status, error }: { status: DocumentStatus; error?: string | null }) {
  const chip = <Chip size="small" color={docColor[status]} label={status.toLowerCase()} />;
  return error ? <Tooltip title={error}>{chip}</Tooltip> : chip;
}

export function IncidentStatusChip({ status }: { status: IncidentStatus }) {
  return <Chip size="small" color={incColor[status]} label={status.toLowerCase()} />;
}

export function SeverityChip({ severity }: { severity: Severity }) {
  return <Chip size="small" variant="outlined" color={sevColor[severity]} label={severity} />;
}
