const en = {
  search: "Search",
  searchClose: "Close",
  searchHint: "Type a word, for example “slider”.",
  found: (count: number) => (count === 1 ? "1 result" : `${count} results`),
  notFound: "Nothing found",
  menu: "Menu",
  pages: "Documentation",
  code: "Code",
  table: "Table",
  copyCode: "Copy the code",
  copied: "Copied",
  skip: "Skip to content",
  previous: "Previous",
  next: "Next",
};

export type DocsCopy = typeof en;

const ko: DocsCopy = {
  search: "검색",
  searchClose: "닫기",
  searchHint: "‘슬라이더’처럼 찾을 말을 적어 보세요.",
  found: (count) => `결과 ${count}개`,
  notFound: "찾은 것이 없습니다",
  menu: "메뉴",
  pages: "문서",
  code: "코드",
  table: "표",
  copyCode: "코드 복사",
  copied: "복사했습니다",
  skip: "본문으로 건너뛰기",
  previous: "이전",
  next: "다음",
};

export const docsCopy = (lang: string): DocsCopy => (lang === "ko" ? ko : en);
