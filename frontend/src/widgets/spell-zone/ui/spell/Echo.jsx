import {Typography} from '@mui/material';
import {useMemo} from 'react';
import {SpellButton} from './SpellButton';

export const Echo = ({disabled}) => {
  const value = useMemo(() => ({
    group: 'word',
    type: 'echo',
    affect: 'none',
    onCellClick: ({wordId}) => ({
      group: 'word',
      type: 'echo',
      wordId
    })
  }), []);

  const tooltip = useMemo(() => {
    return (
      <Typography>
        Показывает для каждой скрытой буквы выбранного слова, гласная она или согласная. Сама буква не открывается. Буквы ъ и ь не классифицируются.
      </Typography>
    );
  }, []);

  return (
    <SpellButton tooltip={tooltip} value={value} disabled={disabled}/>
  );
};
