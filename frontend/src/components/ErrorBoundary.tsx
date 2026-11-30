import { Component, type ErrorInfo, type ReactNode } from 'react';
import { Alert, AlertTitle, Box, Button, Stack } from '@mui/material';

interface Props {
  children: ReactNode;
  /** Changing this value (e.g. the route path) clears the error, so navigating away recovers. */
  resetKey?: string;
}

interface State {
  error: Error | null;
}

/** Catches render errors so one broken page shows a message instead of blanking the whole app. */
export default class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('DevSage UI error:', error, info.componentStack);
  }

  componentDidUpdate(prev: Props) {
    if (this.state.error && prev.resetKey !== this.props.resetKey) this.setState({ error: null });
  }

  render() {
    if (!this.state.error) return this.props.children;
    return (
      <Box sx={{ p: 4, maxWidth: 720, mx: 'auto' }}>
        <Alert severity="error">
          <AlertTitle>Something went wrong on this page</AlertTitle>
          {this.state.error.message}
          <Stack direction="row" spacing={1} sx={{ mt: 2 }}>
            <Button variant="outlined" color="inherit" size="small" onClick={() => this.setState({ error: null })}>
              Try again
            </Button>
            <Button variant="outlined" color="inherit" size="small" onClick={() => window.location.assign('/')}>
              Go to the assistant
            </Button>
          </Stack>
        </Alert>
      </Box>
    );
  }
}
