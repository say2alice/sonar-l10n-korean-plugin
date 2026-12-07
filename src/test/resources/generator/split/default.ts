/*
 * 26.12 원본의 펼침 형식을 줄인 시험 자료입니다.
 */

import firstMessages from './default/first.json' with { type: 'json' };
import secondMessages from "./default/second.json" with { type: 'json' };
import { helper } from './helper';

export const defaultMessages = {
  ...firstMessages,
  inline_key: 'Inline',
  ...secondMessages,
};
