import type { ReactNode } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import {
  AppBar, Box, Chip, Drawer, IconButton, List, ListItemButton, ListItemIcon, ListItemText, Toolbar, Tooltip, Typography,
} from '@mui/material';
import ForumOutlined from '@mui/icons-material/ForumOutlined';
import BuildCircleOutlined from '@mui/icons-material/BuildCircleOutlined';
import ReportProblemOutlined from '@mui/icons-material/ReportProblemOutlined';
import DescriptionOutlined from '@mui/icons-material/DescriptionOutlined';
import InsightsOutlined from '@mui/icons-material/InsightsOutlined';
import Logout from '@mui/icons-material/Logout';
import { useAuth } from '../auth/AuthContext';
import ErrorBoundary from './ErrorBoundary';

const DRAWER = 232;

export default function Layout({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();

  const nav = [
    { to: '/', label: 'Assistant', icon: <ForumOutlined />, active: pathname === '/' || pathname.startsWith('/c/') },
    { to: '/troubleshoot', label: 'Troubleshoot', icon: <BuildCircleOutlined /> },
    { to: '/incidents', label: 'Incidents', icon: <ReportProblemOutlined /> },
    { to: '/documents', label: 'Knowledge base', icon: <DescriptionOutlined /> },
    ...(user?.role === 'ADMIN' ? [{ to: '/admin', label: 'Quality & admin', icon: <InsightsOutlined /> }] : []),
  ];

  return (
    <Box sx={{ display: 'flex', height: '100vh' }}>
      <AppBar position="fixed" color="inherit" elevation={0}
              sx={{ zIndex: (t) => t.zIndex.drawer + 1, borderBottom: 1, borderColor: 'divider' }}>
        <Toolbar>
          <Typography variant="h6" color="primary" sx={{ fontWeight: 800 }}>DevSage</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ ml: 1.5, display: { xs: 'none', md: 'block' } }}>
            Technical support &amp; knowledge assistant
          </Typography>
          <Box sx={{ flex: 1 }} />
          {user?.team && <Chip size="small" label={user.team} sx={{ mr: 1 }} />}
          <Chip size="small" variant="outlined" label={user?.role.toLowerCase()} sx={{ mr: 1 }} />
          <Typography variant="body2" sx={{ mr: 1 }}>{user?.displayName ?? user?.username}</Typography>
          <Tooltip title="Sign out">
            <IconButton onClick={logout} size="small"><Logout fontSize="small" /></IconButton>
          </Tooltip>
        </Toolbar>
      </AppBar>
      <Drawer variant="permanent"
              sx={{ width: DRAWER, flexShrink: 0, '& .MuiDrawer-paper': { width: DRAWER, boxSizing: 'border-box' } }}>
        <Toolbar />
        <List sx={{ px: 1 }}>
          {nav.map((n) => (
            <ListItemButton key={n.to} component={NavLink} to={n.to}
                            selected={n.active ?? pathname.startsWith(n.to)} sx={{ borderRadius: 2, mb: 0.5 }}>
              <ListItemIcon sx={{ minWidth: 36 }}>{n.icon}</ListItemIcon>
              <ListItemText primary={n.label} />
            </ListItemButton>
          ))}
        </List>
      </Drawer>
      <Box component="main" sx={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
        <Toolbar />
        <Box sx={{ flex: 1, minHeight: 0, overflow: 'auto' }}>
          {/* Page-level boundary: a crash in one page keeps the navigation usable. */}
          <ErrorBoundary resetKey={pathname}>{children}</ErrorBoundary>
        </Box>
      </Box>
    </Box>
  );
}
