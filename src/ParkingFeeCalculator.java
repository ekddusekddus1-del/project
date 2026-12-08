import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 주차 요금 계산기. 요금 기준값은 이 클래스 한 곳에만 둔다. (SRS_backend.md 6.2 / FR-P10, NFR-P02)
 *
 * <pre>
 * 주차 시간(분) = 입차 시각 ~ 출차 시각 사이의 분 (초 이하 버림)
 * 주차 시간 ≤ 30 이면  요금 = 1,000
 * 주차 시간 > 30 이면  요금 = 1,000 + ⌈(주차 시간 − 30) ÷ 10⌉ × 500
 * </pre>
 *
 * 예) 75분 → 1,000 + ⌈45 ÷ 10⌉ × 500 = 1,000 + 5 × 500 = 3,500원
 *
 * @author 장민석
 */
public class ParkingFeeCalculator {
    private static final int BASE_MINUTES = 30;   // 기본 시간(분)
    private static final int BASE_FEE = 1000;     // 기본 요금(원)
    private static final int UNIT_MINUTES = 10;   // 추가 요금 단위 시간(분)
    private static final int UNIT_FEE = 500;      // 단위 시간마다 붙는 추가 요금(원)

    /**
     * 입차·출차 시각으로 요금을 계산한다.
     *
     * @param entryTime 입차 시각
     * @param exitTime  출차 시각 (입차 시각과 같거나 늦어야 함, 날짜가 바뀌어도 됨)
     * @return 요금(원), 1,000 이상
     * @throws IllegalArgumentException 인자가 null이거나 출차 시각이 입차 시각보다 빠를 때
     */
    public int calculate(LocalDateTime entryTime, LocalDateTime exitTime) {
        if (entryTime == null || exitTime == null) {
            throw new IllegalArgumentException("입차·출차 시각은 null일 수 없습니다.");
        }
        if (exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("출차 시각이 입차 시각보다 빠릅니다.");
        }

        long minutes = Duration.between(entryTime, exitTime).toMinutes();   // 초 이하는 버려진다
        if (minutes <= BASE_MINUTES) {
            return BASE_FEE;
        }

        long extraMinutes = minutes - BASE_MINUTES;
        // 올림 나눗셈: 10분이 안 되는 자투리도 1단위로 센다.
        // 예) 45분 → (45 + 9) / 10 = 5단위,  40분 → (40 + 9) / 10 = 4단위
        long units = (extraMinutes + UNIT_MINUTES - 1) / UNIT_MINUTES;
        long fee = BASE_FEE + units * UNIT_FEE;

        // 약 80년 넘게 주차한 것처럼 시각을 넣으면 int 범위를 넘으므로 막는다.
        if (fee > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("주차 시간이 너무 길어 요금을 계산할 수 없습니다.");
        }
        return (int) fee;
    }
}
