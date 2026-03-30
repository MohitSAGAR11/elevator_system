package state;

import enums.Direction;
import models.Request;
import service.Elevator;

public interface ElevatorState {
    void move(Elevator elevator);
    void addRequest(Elevator elevator , Request request);
    Direction getDirection();
}
