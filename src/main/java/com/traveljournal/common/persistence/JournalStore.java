package com.traveljournal.common.persistence;

import com.traveljournal.community.mapper.PostMapper;
import com.traveljournal.community.mapper.PublicationMapper;
import com.traveljournal.community.mapper.ReactionMapper;
import com.traveljournal.user.mapper.ProfileMapper;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class JournalStore {

  private final Map<String, DocumentMapper<?>> mappers;
  private final ProfileMapper profiles;
  private final PostMapper posts;
  private final PublicationMapper publications;
  private final ReactionMapper reactions;

  public JournalStore(
    Map<String, DocumentMapper<?>> mappers,
    ProfileMapper profiles,
    PostMapper posts,
    PublicationMapper publications,
    ReactionMapper reactions
  ) {
    this.mappers = Map.copyOf(mappers);
    this.profiles = profiles;
    this.posts = posts;
    this.publications = publications;
    this.reactions = reactions;
  }

  public DocumentMapper<?> documents(String name) {
    var mapper = mappers.get(name + "Mapper");
    if (mapper == null) throw new IllegalArgumentException(
      "Unknown document type: " + name
    );
    return mapper;
  }

  public void lockAccount(String accountId) {
    profiles.lockAccount(accountId);
  }

  public PostMapper posts() {
    return posts;
  }

  public PublicationMapper publications() {
    return publications;
  }

  public List<String> favoritePostIds(String viewer) {
    return reactions.favoritePostIds(viewer);
  }
}
