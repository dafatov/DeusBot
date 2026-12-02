import {Typography} from '@mui/material';
import {useMemo} from 'react';
import {SpellButton} from './SpellButton';

export const Loner = ({disabled}) => {
  const value = useMemo(() => ({
    group: 'area',
    type: 'loner',
    affect: 'none',
    radius: 3,
    onCellClick: ({x, y}) => ({
      group: 'area',
      type: 'loner',
      x,
      y
    })
  }), []);

  const tooltip = useMemo(() => {
    return (
      <Typography>
        Открывает случайную закрытую клетку в квадрате 7×7 вокруг выбранной, если её буква встречается в этом квадрате ровно один раз (открытые клетки
        тоже учитываются).
      </Typography>
    );
  }, []);

  return (
    <SpellButton tooltip={tooltip} value={value} disabled={disabled}/>
  );
};
