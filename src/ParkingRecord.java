import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 입차 한 번에 대한 기록. (SRS_backend.md 6.3)
 *
 * <pre>
 * 필드          입차 직후        출차 후
 * vehicle       입차한 차량      그대로
 * spaceNumber   배정된 칸 번호   그대로
 * entryTime     입차 시각        그대로
 * exitTime      null             출차 시각
 * fee           0                계산된 요금
 * </pre>
 *
 * 프론트엔드는 getter로 값을 읽기만 한다. 기록을 만들고(생성자) 출차를 채우는(complete) 일은
 * ParkingManager만 한다.
 *
 * @author 장민석
 */
public class ParkingRecord {
    private final Vehicle vehicle;
    private final int spaceNumber;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;   // null이면 아직 주차 중
    private int fee;                  // 출차 전에는 0

    /**
     * 입차 기록을 만든다. ParkingManager만 호출한다.
     *
     * @throws IllegalArgumentException vehicle·entryTime이 null이거나 spaceNumber가 1보다 작을 때
     */
    ParkingRecord(Vehicle vehicle, int spaceNumber, LocalDateTime entryTime) {
        if (vehicle == null || entryTime == null) {
            throw new IllegalArgumentException("vehicle과 entryTime은 null일 수 없습니다.");
        }
        if (spaceNumber < 1) {
            throw new IllegalArgumentException("칸 번호는 1 이상이어야 합니다: " + spaceNumber);
        }
        this.vehicle = vehicle;
        this.spaceNumber = spaceNumber;
        this.entryTime = entryTime;
        this.exitTime = null;
        this.fee = 0;
    }

    /** 입차한 차량. */
    public Vehicle getVehicle() {
        return vehicle;
    }

    /** 배정된 칸 번호. */
    public int getSpaceNumber() {
        return spaceNumber;
    }

    /** 입차 시각. */
    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    /** 출차 시각. 아직 주차 중이면 null. */
    public LocalDateTime getExitTime() {
        return exitTime;
    }

    /** 요금(원). 아직 주차 중이면 0. */
    public int getFee() {
        return fee;
    }

    /** 아직 주차 중이면 true (출차 시각이 비어 있으면 주차 중이다). */
    public boolean isParked() {
        return exitTime == null;
    }

    /**
     * 주차 시간(분). 입차~출차 사이의 분이며, 초 이하는 버린다.
     * 아직 주차 중이면 0을 돌려준다. (getFee()가 출차 전에 0인 것과 같은 규칙)
     */
    public long getParkedMinutes() {
        if (isParked()) {
            return 0;
        }
        return Duration.between(entryTime, exitTime).toMinutes();
    }

    /**
     * 출차 시각과 요금을 채운다. ParkingManager만 호출한다.
     *
     * @throws IllegalStateException    이미 출차가 끝난 기록일 때
     * @throws IllegalArgumentException exitTime이 null이거나 입차 시각보다 빠를 때, fee가 음수일 때
     */
    void complete(LocalDateTime exitTime, int fee) {
        if (!isParked()) {
            throw new IllegalStateException("이미 출차가 끝난 기록입니다.");
        }
        if (exitTime == null || exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("출차 시각이 올바르지 않습니다: " + exitTime);
        }
        if (fee < 0) {
            throw new IllegalArgumentException("요금은 0 이상이어야 합니다: " + fee);
        }
        this.exitTime = exitTime;
        this.fee = fee;
    }

    /** 디버깅용 한 줄 요약. 화면 출력 형식은 프론트엔드가 정한다. */
    @Override
    public String toString() {
        return "ParkingRecord{" + vehicle.getPlateNumber()
                + ", " + spaceNumber + "번 칸"
                + ", 입차=" + entryTime
                + ", 출차=" + (isParked() ? "미출차" : exitTime)
                + ", 요금=" + fee + "}";
    }
}
