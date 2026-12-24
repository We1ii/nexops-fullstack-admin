package com.nexops.event;

import com.nexops.entity.OpsServiceProbe;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * Domain event published whenever a service health probe detects a DOWN status.
 */
@Getter
public class ProbeDownEvent extends ApplicationEvent {

    private final OpsServiceProbe probe;

    public ProbeDownEvent(Object source, OpsServiceProbe probe) {
        super(source);
        this.probe = probe;
    }
}
