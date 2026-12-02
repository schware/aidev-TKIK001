"use client";

import { useEffect, useRef } from "react";
import { Icon } from "./Icon";
import styles from "./ui.module.css";

/**
 * 화면 안의 확인 창 (#25, Cobalt Archive 시안의 modal). 브라우저 기본 `confirm` 창 대신 쓴다.
 * HTML `<dialog>`의 `showModal()`을 써서 Esc·바깥 포커스 막기는 브라우저가 한다.
 *
 * @param props.open         열려 있는지
 * @param props.title        제목 (예: "문서를 공개할까요?")
 * @param props.message      설명. 줄바꿈(`\n`)을 그대로 보인다
 * @param props.confirmLabel 확인 버튼 글자 (예: "문서 공개하기")
 * @param props.danger       확인 버튼을 위험(빨강) 모양으로
 * @param props.onConfirm    확인을 눌렀을 때
 * @param props.onClose      취소·닫기·Esc
 */
export function ConfirmDialog(props: {
  open: boolean;
  title: string;
  message: string;
  confirmLabel: string;
  danger?: boolean;
  onConfirm: () => void;
  onClose: () => void;
}) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const d = ref.current;
    if (!d) return;
    // jsdom 등 showModal이 없는 곳에서는 open 속성만 쓴다.
    if (props.open && !d.open) {
      if (typeof d.showModal === "function") d.showModal();
      else d.setAttribute("open", "");
    } else if (!props.open && d.open) {
      if (typeof d.close === "function") d.close();
      else d.removeAttribute("open");
    }
  }, [props.open]);

  return (
    <dialog
      ref={ref}
      className={styles.dialog}
      aria-labelledby="confirm-title"
      onClose={props.onClose}
      onCancel={(e) => {
        e.preventDefault();
        props.onClose();
      }}
    >
      <div className={styles.dialogBody}>
        <div>
          <h2 id="confirm-title" className={styles.dialogTitle}>
            {props.title}
          </h2>
          <p className={styles.dialogText}>{props.message}</p>
        </div>
        <button type="button" className={styles.dialogClose} aria-label="닫기" onClick={props.onClose}>
          <Icon name="close" />
        </button>
      </div>
      <div className={styles.dialogFooter}>
        <button type="button" className={styles.btn} onClick={props.onClose}>
          취소
        </button>
        <button
          type="button"
          className={`${styles.btn} ${props.danger ? styles.dangerSolid : styles.primary}`}
          onClick={props.onConfirm}
        >
          {props.confirmLabel}
        </button>
      </div>
    </dialog>
  );
}
