import {Typography} from '@mui/material';
import {useMemo} from 'react';
import {SpellButton} from './SpellButton';

export const Crucifix = ({disabled}) => {
  const value = useMemo(() => ({
    group: 'area',
    type: 'crucifix',
    affect: 'end_turn',
    radius: 0,
    onCellClick: ({x, y}) => ({
      group: 'area',
      type: 'crucifix',
      x,
      y
    })
  }), []);

  const tooltip = useMemo(() => {
    return (
      <Typography>
        Открывает выбранную закрытую клетку и крест от неё (до 2 клеток в каждую из 4 сторон). Кольцо на каждом расстоянии открывается только целиком
        — если хотя бы одна клетка уже открыта или отсутствует, крест останавливается.
      </Typography>
    );
  }, []);

  return (
    <SpellButton tooltip={tooltip} value={value} disabled={disabled}/>
  );
};
