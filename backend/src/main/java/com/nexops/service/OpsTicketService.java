package com.nexops.service;

import com.nexops.common.PageResult;
import com.nexops.dto.TicketAcceptRequest;
import com.nexops.dto.TicketCommentRequest;
import com.nexops.dto.TicketCreateRequest;
import com.nexops.dto.TicketTransitionRequest;
import com.nexops.entity.OpsTicket;
import com.nexops.entity.OpsTicketAttachment;
import com.nexops.entity.OpsTicketComment;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface OpsTicketService {

    PageResult<OpsTicket> page(long current, long size, String keyword, String status, String priority, String category, String scope);

    Map<String, Object> detail(Long id);

    OpsTicket create(TicketCreateRequest req);

    OpsTicket transition(Long id, TicketTransitionRequest req);

    OpsTicket accept(Long id, TicketAcceptRequest req);

    OpsTicketComment addComment(Long id, TicketCommentRequest req);

    OpsTicketAttachment uploadAttachment(Long id, MultipartFile file);

    AttachmentDownload loadAttachment(Long attachmentId);

    class AttachmentDownload {
        private final OpsTicketAttachment meta;
        private final Resource resource;

        public AttachmentDownload(OpsTicketAttachment meta, Resource resource) {
            this.meta = meta;
            this.resource = resource;
        }

        public OpsTicketAttachment getMeta() {
            return meta;
        }

        public Resource getResource() {
            return resource;
        }
    }
}
