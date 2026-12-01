package io.github.schware.archive.common.value;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 파일(Front Matter)과 DB에서 표기가 다른 값을 가진 enum (DOC-08).
 *
 * <p>DB에는 enum 이름(대문자, 예: {@code PUBLIC})을 그대로 저장하고, 파일에는 {@link #fileValue()}가
 * 돌려주는 소문자 값(예: {@code public})을 쓴다. 대응 표는 v0.9.1 Tech §2.4에 있다.
 */
public interface FileValueEnum {

    /**
     * 이 값을 파일(Front Matter)에 쓸 때의 표기를 돌려준다.
     *
     * @return 소문자 파일 표기. null이 아니다.
     */
    String fileValue();

    /**
     * 파일 표기를 enum 값으로 바꾼다.
     *
     * <p>대소문자를 바꾸지 않고 정확히 같은 표기만 받는다. 표에 없는 값(옛 {@code team} 포함)은 거부한다(Tech §2.4).
     *
     * @param type      변환할 enum 타입
     * @param fileValue 파일에 적힌 값
     * @param <E>       enum 타입
     * @return 대응하는 enum 값
     * @throws InvalidFileValueException 값이 null이거나 표에 없을 때
     */
    static <E extends Enum<E> & FileValueEnum> E fromFileValue(Class<E> type, String fileValue) {
        if (fileValue == null) {
            throw new InvalidFileValueException(type.getSimpleName() + " value is missing");
        }
        for (E constant : type.getEnumConstants()) {
            if (constant.fileValue().equals(fileValue)) {
                return constant;
            }
        }
        String allowed = Arrays.stream(type.getEnumConstants())
                .map(FileValueEnum::fileValue)
                .collect(Collectors.joining(", "));
        throw new InvalidFileValueException(
                type.getSimpleName() + " value '" + fileValue + "' is not allowed (allowed: " + allowed + ")");
    }
}
