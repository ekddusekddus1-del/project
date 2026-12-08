/**
 * 주차 칸 하나. 자기 번호와, 지금 어떤 차가 서 있는지를 안다.
 * (SRS_backend.md 7.2, 7.3)
 *
 * @author 장민석
 */
public class ParkingSpace {
    private final int number;          // 칸 번호 (1부터)
    private Vehicle parkedVehicle;     // 서 있는 차. null이면 빈 칸

    /**
     * @param number 칸 번호 (1 이상)
     * @throws IllegalArgumentException number가 1보다 작을 때
     */
    public ParkingSpace(int number) {
        if (number < 1) {
            throw new IllegalArgumentException("칸 번호는 1 이상이어야 합니다: " + number);
        }
        this.number = number;
    }

    /** 칸 번호를 돌려준다. */
    public int getNumber() {
        return number;
    }

    /** 빈 칸이면 true. */
    public boolean isEmpty() {
        return parkedVehicle == null;
    }

    /** 서 있는 차를 돌려준다. 빈 칸이면 null. */
    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }

    /**
     * 칸에 차를 세운다.
     *
     * @param vehicle 세울 차 (null 불가)
     * @throws IllegalArgumentException vehicle이 null일 때
     * @throws IllegalStateException    이미 차가 서 있을 때
     */
    public void occupy(Vehicle vehicle) {
        if (vehicle == null) {
            throw new IllegalArgumentException("vehicle은 null일 수 없습니다.");
        }
        if (!isEmpty()) {
            throw new IllegalStateException(number + "번 칸에는 이미 차가 있습니다.");
        }
        this.parkedVehicle = vehicle;
    }

    /** 칸을 비운다. */
    public void release() {
        this.parkedVehicle = null;
    }
}
