import {Visibility, VisibilityOff} from '@mui/icons-material';
import {Fab, Tooltip} from '@mui/material';

export const SpectatorLetterToggle = ({showHiddenLetters, onToggle}) => (
  <Tooltip arrow disableInteractive title={showHiddenLetters
    ? 'Скрывать буквы нераскрытых слов'
    : 'Показывать буквы нераскрытых слов'}>
    <Fab
      color="primary"
      size="small"
      onClick={onToggle}
      sx={{position: 'absolute', bottom: 16, left: '50%', transform: 'translateX(-50%)', zIndex: 2, opacity: 0.8}}
    >
      {showHiddenLetters ? <Visibility/> : <VisibilityOff/>}
    </Fab>
  </Tooltip>
);