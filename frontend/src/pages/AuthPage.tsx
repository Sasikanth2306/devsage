import { useState } from 'react';
import { Link as RouterLink, Navigate } from 'react-router-dom';
import { Alert, Box, Button, Link, Paper, Stack, TextField, Typography } from '@mui/material';
import { useAuth } from '../auth/AuthContext';

export default function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { user, login, register } = useAuth();
  const [form, setForm] = useState({ username: '', email: '', password: '', displayName: '', team: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const isRegister = mode === 'register';

  if (user) return <Navigate to="/" replace />;

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      if (isRegister) {
        await register({ ...form, displayName: form.displayName || undefined, team: form.team || undefined });
      } else {
        await login(form.username, form.password);
      }
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };

  const field = (name: keyof typeof form, label: string, type = 'text', required = true) => (
    <TextField label={label} type={type} value={form[name]} required={required}
               onChange={(e) => setForm({ ...form, [name]: e.target.value })} />
  );

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', bgcolor: 'background.default' }}>
      <Paper component="form" onSubmit={submit} sx={{ p: 4, width: 380 }}>
        <Stack spacing={2}>
          <Box>
            <Typography variant="h5" color="primary">DevSage</Typography>
            <Typography variant="body2" color="text.secondary">
              {isRegister ? 'Create your account' : 'Answers from your engineering knowledge base, with sources'}
            </Typography>
          </Box>
          {error && <Alert severity="error">{error}</Alert>}
          {field('username', 'Username')}
          {isRegister && field('email', 'Email', 'email')}
          {isRegister && field('displayName', 'Display name', 'text', false)}
          {isRegister && field('team', 'Team (e.g. payments)', 'text', false)}
          {field('password', 'Password', 'password')}
          <Button type="submit" variant="contained" size="large" disabled={busy}>
            {isRegister ? 'Create account' : 'Sign in'}
          </Button>
          <Typography variant="body2" color="text.secondary">
            {isRegister
              ? <>Have an account? <Link component={RouterLink} to="/login">Sign in</Link></>
              : <>New here? <Link component={RouterLink} to="/register">Create an account</Link></>}
          </Typography>
        </Stack>
      </Paper>
    </Box>
  );
}
