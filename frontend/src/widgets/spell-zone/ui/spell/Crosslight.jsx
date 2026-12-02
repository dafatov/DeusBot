import {Typography} from '@mui/material';
import {useMemo} from 'react';
import {SpellButton} from './SpellButton';

export const Crosslight = ({disabled}) => {
  const value = useMemo(() => ({
    group: 'word',
    type: 'crosslight',
    affect: 'none',
    onCellClick: ({wordId}) => ({
      group: 'word',
      type: 'crosslight',
      wordId
    })
  }), []);

  const tooltip = useMemo(() => {
    return (
      <Typography>
        Выберите слово на поле. Все его пересечения с другими словами, которые ещё не открыты, будут открыты. Уже открытые клетки и клетки, не
        являющиеся пересечениями, не затрагиваются.
      </Typography>
    );
  }, []);

  return (
    <SpellButton tooltip={tooltip} value={value} disabled={disabled}/>
  );
};
